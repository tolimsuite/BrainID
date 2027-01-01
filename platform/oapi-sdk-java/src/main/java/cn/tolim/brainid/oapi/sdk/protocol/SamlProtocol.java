package cn.tolim.brainid.oapi.sdk.protocol;

import cn.tolim.brainid.oapi.sdk.config.Config;
import cn.tolim.brainid.oapi.sdk.config.ProtocolType;
import cn.tolim.brainid.oapi.sdk.crypto.Crypto;
import cn.tolim.brainid.oapi.sdk.crypto.HttpSupport;
import cn.tolim.brainid.oapi.sdk.crypto.PemSupport;
import cn.tolim.brainid.oapi.sdk.crypto.UrlCodec;
import cn.tolim.brainid.oapi.sdk.crypto.XmlSecurity;
import cn.tolim.brainid.oapi.sdk.error.ConfigError;
import cn.tolim.brainid.oapi.sdk.error.InvalidRequest;
import cn.tolim.brainid.oapi.sdk.error.InvalidToken;
import cn.tolim.brainid.oapi.sdk.error.ServerError;
import cn.tolim.brainid.oapi.sdk.error.StorageError;
import cn.tolim.brainid.oapi.sdk.model.AuthResult;
import cn.tolim.brainid.oapi.sdk.model.LoginStartResult;
import cn.tolim.brainid.oapi.sdk.model.PendingLogin;
import cn.tolim.brainid.oapi.sdk.model.Session;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.Signature;
import java.security.cert.X509Certificate;
import java.security.interfaces.RSAPrivateKey;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.zip.Deflater;
import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/** SAML 2.0 SP protocol implementation (AuthnRequest HTTP-Redirect, ACS HTTP-POST). */
public class SamlProtocol implements Protocol {
    private static final String SAML_PROTOCOL_NS = "urn:oasis:names:tc:SAML:2.0:protocol";
    private static final String SAML_ASSERTION_NS = "urn:oasis:names:tc:SAML:2.0:assertion";
    private static final String SAML_METADATA_NS = "urn:oasis:names:tc:SAML:2.0:metadata";
    private static final String REDIRECT_BINDING = "urn:oasis:names:tc:SAML:2.0:bindings:HTTP-Redirect";
    private static final String STATUS_SUCCESS = "urn:oasis:names:tc:SAML:2.0:status:Success";
    private static final int MAX_SAML_RESPONSE_BYTES = 2 * 1024 * 1024;
    private static final DateTimeFormatter INSTANT_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'").withZone(ZoneOffset.UTC);

    private volatile X509Certificate metadataCertificate;
    private volatile long metadataFetchedAt;
    private final Object metadataLock = new Object();

    @Override
    public ProtocolType type() {
        return ProtocolType.SAML;
    }

    @Override
    public LoginStartResult startLogin(ProtocolContext context, String redirectAfter) {
        Config config = context.getConfig();
        String requestId = "_" + UUID.randomUUID();
        String state = Crypto.randomToken(32);
        long now = context.now();
        String safeRedirect = ProtocolSupport.sanitizeRedirectAfter(redirectAfter);
        PendingLogin pending = new PendingLogin(
                state,
                null,
                null,
                safeRedirect,
                now,
                now + config.getPendingLoginTtlSeconds(),
                requestId,
                Crypto.sha256Hex(state));
        context.savePending(pending);
        String xml = buildAuthnRequest(config, requestId, now);
        byte[] deflated = rawDeflate(xml.getBytes(StandardCharsets.UTF_8));
        String samlRequest = Base64.getEncoder().encodeToString(deflated);
        String query = "SAMLRequest=" + UrlCodec.encode(samlRequest)
                + "&RelayState=" + UrlCodec.encode(state);
        String privateKeyPem = config.getSamlSpPrivateKey();
        if (privateKeyPem != null && !privateKeyPem.trim().isEmpty()) {
            String sigAlg = XmlSecurity.RSA_SHA256_URI;
            String signingInput = query + "&SigAlg=" + UrlCodec.encode(sigAlg);
            RSAPrivateKey key;
            try {
                key = PemSupport.parseRsaPrivateKey(privateKeyPem);
            } catch (RuntimeException e) {
                throw new ConfigError("invalid saml_sp_private_key");
            }
            try {
                Signature signer = Signature.getInstance("SHA256withRSA");
                signer.initSign(key);
                signer.update(signingInput.getBytes(StandardCharsets.US_ASCII));
                byte[] signature = signer.sign();
                query = signingInput + "&Signature="
                        + UrlCodec.encode(Base64.getEncoder().encodeToString(signature));
            } catch (Exception e) {
                throw new ConfigError("unable to sign SAML AuthnRequest");
            }
        }
        String url = config.getUnifiedLoginEndpoint() + "?" + query;
        return new LoginStartResult(url, state);
    }

    private static String buildAuthnRequest(Config config, String requestId, long now) {
        String issueInstant = INSTANT_FORMAT.format(Instant.ofEpochSecond(now));
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<samlp:AuthnRequest xmlns:samlp=\"" + SAML_PROTOCOL_NS + "\""
                + " xmlns:saml=\"" + SAML_ASSERTION_NS + "\""
                + " ID=\"" + XmlSecurity.escapeAttribute(requestId) + "\""
                + " Version=\"2.0\""
                + " IssueInstant=\"" + issueInstant + "\""
                + " Destination=\"" + XmlSecurity.escapeAttribute(config.getSamlIdpSsoUrl()) + "\""
                + " ProtocolBinding=\"" + REDIRECT_BINDING + "\""
                + " AssertionConsumerServiceURL=\""
                + XmlSecurity.escapeAttribute(config.getSamlAcsUrl()) + "\">"
                + "<saml:Issuer>" + XmlSecurity.escapeText(config.getSamlSpEntityId()) + "</saml:Issuer>"
                + "<samlp:NameIDPolicy Format=\""
                + XmlSecurity.escapeAttribute(config.getSamlNameIdFormat())
                + "\" AllowCreate=\"true\"></samlp:NameIDPolicy>"
                + "</samlp:AuthnRequest>";
    }

    private static byte[] rawDeflate(byte[] input) {
        Deflater deflater = new Deflater(Deflater.DEFAULT_COMPRESSION, true);
        try {
            deflater.setInput(input);
            deflater.finish();
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            while (!deflater.finished()) {
                int count = deflater.deflate(buffer);
                if (count <= 0) {
                    break;
                }
                output.write(buffer, 0, count);
            }
            return output.toByteArray();
        } finally {
            deflater.end();
        }
    }

    @Override
    public AuthResult handleCallback(ProtocolContext context, Map<String, String> params,
                                     String loginStateCookie) {
        Config config = context.getConfig();
        Map<String, String> input = params == null ? Map.of() : params;
        String samlResponse = input.get("SAMLResponse");
        if (samlResponse == null || samlResponse.trim().isEmpty()) {
            throw new InvalidRequest("missing SAMLResponse");
        }
        byte[] decoded;
        try {
            String compact = samlResponse.replaceAll("\\s", "");
            decoded = Base64.getDecoder().decode(compact);
        } catch (RuntimeException e) {
            throw new InvalidToken("invalid SAMLResponse encoding");
        }
        if (decoded.length > MAX_SAML_RESPONSE_BYTES) {
            throw new InvalidToken("SAMLResponse too large");
        }
        Document responseDocument;
        try {
            responseDocument = XmlSecurity.parseXml(new String(decoded, StandardCharsets.UTF_8));
        } catch (XmlSecurity.XmlException e) {
            throw new InvalidToken("malformed SAML XML");
        }
        Element responseRoot = responseDocument.getDocumentElement();
        if (responseRoot == null
                || !"Response".equals(XmlSecurity.localName(responseRoot))
                || !SAML_PROTOCOL_NS.equals(responseRoot.getNamespaceURI())) {
            throw new InvalidToken("invalid SAML response");
        }
        List<Element> plainAssertions =
                XmlSecurity.directChildren(responseRoot, SAML_ASSERTION_NS, "Assertion");
        List<Element> encryptedAssertions =
                XmlSecurity.directChildren(responseRoot, SAML_ASSERTION_NS, "EncryptedAssertion");
        if (plainAssertions.size() > 1 || encryptedAssertions.size() > 1) {
            throw new InvalidToken("multiple SAML assertions");
        }
        if (!plainAssertions.isEmpty() && !encryptedAssertions.isEmpty()) {
            throw new InvalidToken("ambiguous SAML assertion");
        }
        Document assertionDocument;
        Element assertion;
        if (!encryptedAssertions.isEmpty()) {
            if (countElementsByLocalName(responseRoot, "Assertion") > 0) {
                throw new InvalidToken("ambiguous SAML assertion");
            }
            assertionDocument = decryptAssertion(context, encryptedAssertions.get(0));
            assertion = assertionDocument.getDocumentElement();
            if (assertion == null
                    || !"Assertion".equals(XmlSecurity.localName(assertion))
                    || !SAML_ASSERTION_NS.equals(assertion.getNamespaceURI())) {
                throw new InvalidToken("invalid decrypted SAML assertion");
            }
            if (countElementsByLocalName(assertion, "Assertion") != 1) {
                throw new InvalidToken("multiple SAML assertions");
            }
            XmlSecurity.assertUniqueIds(responseDocument, assertionDocument);
        } else {
            if (plainAssertions.isEmpty()) {
                throw new InvalidToken("missing SAML assertion");
            }
            assertionDocument = responseDocument;
            assertion = plainAssertions.get(0);
            if (countElementsByLocalName(responseRoot, "Assertion") != 1) {
                throw new InvalidToken("multiple SAML assertions");
            }
            XmlSecurity.assertUniqueIds(responseDocument);
        }

        Element responseSignature = XmlSecurity.directSignature(responseRoot);
        Element assertionSignature = XmlSecurity.directSignature(assertion);
        if (config.isSamlRequireSignature()
                && responseSignature == null && assertionSignature == null) {
            throw new InvalidToken("missing SAML signature");
        }
        if (responseSignature != null || assertionSignature != null) {
            X509Certificate idpCertificate = resolveIdpCertificate(context);
            if (responseSignature != null) {
                XmlSecurity.validateEnvelopedSignature(
                        responseRoot, responseSignature, idpCertificate.getPublicKey());
            }
            if (assertionSignature != null) {
                XmlSecurity.validateEnvelopedSignature(
                        assertion, assertionSignature, idpCertificate.getPublicKey());
            }
        }

        ValidatedAssertion validated = validateAssertion(config, responseRoot, assertion, input, context);
        redirectAfterFromPending(
                context, validated.inResponseTo, input.get("RelayState"), validated, loginStateCookie);
        markSeen(context, "saml:response:" + validated.responseId);
        markSeen(context, "saml:assertion:" + validated.assertionId);
        Session session = context.createAndSaveSession(
                validated.subject,
                validated.sid,
                "",
                "",
                null,
                validated.claims);
        return new AuthResult(session, validated.redirectAfter);
    }

    private void markSeen(ProtocolContext context, String key) {
        boolean fresh;
        try {
            fresh = context.getRevocationStore().markJtiSeen(
                    key, context.getConfig().getRevocationTtlSeconds());
        } catch (StorageError e) {
            throw e;
        } catch (RuntimeException e) {
            throw new StorageError("revocation store failure", e);
        }
        if (!fresh) {
            throw new InvalidToken("replayed SAML response");
        }
    }

    private void redirectAfterFromPending(ProtocolContext context, String inResponseTo,
                                          String relayState, ValidatedAssertion validated,
                                          String loginStateCookie) {
        String redirect = "/";
        boolean relayNonEmpty = relayState != null && !relayState.isEmpty();
        if (inResponseTo != null) {
            PendingLogin pending = context.consumePendingByRequestId(inResponseTo);
            if (pending == null) {
                throw new InvalidToken("unknown or expired SAML InResponseTo");
            }
            if (pending.getExpiresAt() <= context.now()) {
                throw new InvalidToken("expired SAML InResponseTo");
            }
            if (relayNonEmpty && !relayState.equals(pending.getState())) {
                throw new InvalidToken("SAML RelayState mismatch");
            }
            ProtocolSupport.verifyPendingStateCookie(pending, loginStateCookie);
            if (pending.getRedirectAfter() != null && !pending.getRedirectAfter().isEmpty()) {
                redirect = pending.getRedirectAfter();
            }
        } else if (relayNonEmpty) {
            PendingLogin pending = context.consumePending(relayState);
            if (pending != null) {
                if (pending.getExpiresAt() <= context.now()) {
                    throw new InvalidToken("expired SAML RelayState");
                }
                ProtocolSupport.verifyPendingStateCookie(pending, loginStateCookie);
                if (pending.getRedirectAfter() != null && !pending.getRedirectAfter().isEmpty()) {
                    redirect = pending.getRedirectAfter();
                }
            } else if (context.getConfig().isSamlAllowUnsolicited()) {
                redirect = "/";
            } else {
                throw new InvalidToken("unsolicited SAML response not allowed");
            }
        } else if (context.getConfig().isSamlAllowUnsolicited()) {
            redirect = "/";
        } else {
            throw new InvalidToken("unsolicited SAML response not allowed");
        }
        validated.redirectAfter = redirect;
    }

    private Document decryptAssertion(ProtocolContext context, Element encryptedAssertion) {
        Config config = context.getConfig();
        String privateKeyPem = config.getSamlSpEncryptionPrivateKey();
        if (privateKeyPem == null || privateKeyPem.trim().isEmpty()) {
            throw new InvalidToken("missing SP encryption private key");
        }
        RSAPrivateKey privateKey;
        try {
            privateKey = PemSupport.parseRsaPrivateKey(privateKeyPem);
        } catch (RuntimeException e) {
            throw new InvalidToken("invalid SP encryption private key");
        }
        try {
            Element encryptedData = directChildByLocalName(encryptedAssertion, "EncryptedData");
            if (encryptedData == null) {
                throw new InvalidToken("invalid EncryptedAssertion");
            }
            Element cipherData = directChildByLocalName(encryptedData, "CipherData");
            Element cipherValue = cipherData == null ? null : directChildByLocalName(cipherData, "CipherValue");
            if (cipherValue == null) {
                throw new InvalidToken("invalid EncryptedAssertion");
            }
            byte[] payload = decodeBase64Xml(cipherValue.getTextContent());
            Element encryptedKey = findFirstDescendantByLocalName(encryptedData, "EncryptedKey");
            if (encryptedKey == null) {
                throw new InvalidToken("invalid EncryptedAssertion");
            }
            Element keyCipherData = directChildByLocalName(encryptedKey, "CipherData");
            Element keyCipherValue = keyCipherData == null
                    ? null : directChildByLocalName(keyCipherData, "CipherValue");
            if (keyCipherValue == null) {
                throw new InvalidToken("invalid EncryptedAssertion");
            }
            byte[] encryptedKeyBytes = decodeBase64Xml(keyCipherValue.getTextContent());
            Cipher rsa = Cipher.getInstance("RSA/ECB/OAEPWithSHA-1AndMGF1Padding");
            rsa.init(Cipher.DECRYPT_MODE, privateKey);
            byte[] aesKey = rsa.doFinal(encryptedKeyBytes);
            if (aesKey.length != 32) {
                throw new InvalidToken("invalid SAML content encryption key");
            }
            if (payload.length <= 16 || (payload.length - 16) % 16 != 0) {
                throw new InvalidToken("invalid encrypted SAML assertion");
            }
            byte[] iv = new byte[16];
            System.arraycopy(payload, 0, iv, 0, 16);
            byte[] ciphertext = new byte[payload.length - 16];
            System.arraycopy(payload, 16, ciphertext, 0, ciphertext.length);
            Cipher aes = Cipher.getInstance("AES/CBC/PKCS5Padding");
            aes.init(Cipher.DECRYPT_MODE, new SecretKeySpec(aesKey, "AES"), new IvParameterSpec(iv));
            byte[] plain = aes.doFinal(ciphertext);
            Document document;
            try {
                document = XmlSecurity.parseXml(new String(plain, StandardCharsets.UTF_8));
            } catch (XmlSecurity.XmlException e) {
                throw new InvalidToken("invalid decrypted SAML assertion");
            }
            Element root = document.getDocumentElement();
            if (root == null || !"Assertion".equals(XmlSecurity.localName(root))) {
                throw new InvalidToken("invalid decrypted SAML assertion");
            }
            return document;
        } catch (InvalidToken e) {
            throw e;
        } catch (Exception e) {
            throw new InvalidToken("failed to decrypt SAML assertion");
        }
    }

    private static byte[] decodeBase64Xml(String value) {
        if (value == null) {
            throw new IllegalArgumentException("empty base64");
        }
        String compact = value.replaceAll("\\s", "");
        if (compact.isEmpty()) {
            throw new IllegalArgumentException("empty base64");
        }
        return Base64.getDecoder().decode(compact);
    }

    private X509Certificate resolveIdpCertificate(ProtocolContext context) {
        Config config = context.getConfig();
        String configured = config.getSamlIdpCertificate();
        if (configured != null && !configured.trim().isEmpty()) {
            try {
                return PemSupport.parseCertificate(configured);
            } catch (RuntimeException e) {
                throw new InvalidToken("invalid IdP certificate");
            }
        }
        long now = context.now();
        X509Certificate cached = metadataCertificate;
        long ttl = config.getJwksCacheTtlSeconds();
        if (cached != null && ttl > 0 && now - metadataFetchedAt < ttl) {
            return cached;
        }
        synchronized (metadataLock) {
            cached = metadataCertificate;
            if (cached != null && ttl > 0 && now - metadataFetchedAt < ttl) {
                return cached;
            }
            String metadataUrl = config.getSamlIdpMetadataUrl();
            HttpSupport.Result response;
            try {
                response = context.getHttp().get(metadataUrl, Map.of("Accept", "application/xml"));
            } catch (HttpSupport.TransportException e) {
                throw new ServerError("SAML metadata fetch failed");
            }
            if (!response.isSuccessful()) {
                throw new ServerError("SAML metadata endpoint returned HTTP " + response.status());
            }
            Document document;
            try {
                document = XmlSecurity.parseXml(response.text());
            } catch (XmlSecurity.XmlException e) {
                throw new ServerError("invalid SAML metadata");
            }
            Element root = document.getDocumentElement();
            if (root == null || !"EntityDescriptor".equals(XmlSecurity.localName(root))) {
                throw new InvalidToken("invalid SAML metadata");
            }
            if (root.hasAttribute("entityID")
                    && !root.getAttribute("entityID").equals(config.getSamlIdpEntityId())) {
                throw new InvalidToken("IdP entity ID mismatch");
            }
            Element certificateElement = findFirstDescendant(root, XmlSecurity.DSIG_NS, "X509Certificate");
            if (certificateElement == null) {
                certificateElement = findFirstDescendantByLocalName(root, "X509Certificate");
            }
            String certificateText = certificateElement == null ? null : XmlSecurity.trimmedText(certificateElement);
            if (certificateText == null || certificateText.isEmpty()) {
                throw new InvalidToken("SAML metadata missing certificate");
            }
            X509Certificate certificate;
            try {
                certificate = PemSupport.parseCertificate(certificateText);
            } catch (RuntimeException e) {
                throw new InvalidToken("invalid IdP certificate");
            }
            metadataCertificate = certificate;
            metadataFetchedAt = now;
            return certificate;
        }
    }

    private ValidatedAssertion validateAssertion(Config config, Element responseRoot, Element assertion,
                                                 Map<String, String> input, ProtocolContext context) {
        String responseId = requiredId(responseRoot);
        String assertionId = requiredId(assertion);
        Element status = XmlSecurity.directChild(responseRoot, SAML_PROTOCOL_NS, "Status");
        Element statusCode = status == null ? null
                : XmlSecurity.directChild(status, SAML_PROTOCOL_NS, "StatusCode");
        if (statusCode == null || !STATUS_SUCCESS.equals(statusCode.getAttribute("Value"))) {
            throw new InvalidToken("SAML status not success");
        }
        String idpEntityId = config.getSamlIdpEntityId();
        Element responseIssuer = XmlSecurity.directChild(responseRoot, SAML_ASSERTION_NS, "Issuer");
        if (responseIssuer == null
                || !idpEntityId.equals(XmlSecurity.trimmedText(responseIssuer))) {
            throw new InvalidToken("SAML issuer mismatch");
        }
        Element assertionIssuer = XmlSecurity.directChild(assertion, SAML_ASSERTION_NS, "Issuer");
        if (assertionIssuer == null
                || !idpEntityId.equals(XmlSecurity.trimmedText(assertionIssuer))) {
            throw new InvalidToken("SAML issuer mismatch");
        }
        String acsUrl = config.getSamlAcsUrl();
        if (responseRoot.hasAttribute("Destination")
                && !acsUrl.equals(responseRoot.getAttribute("Destination"))) {
            throw new InvalidToken("SAML destination mismatch");
        }
        long now = context.now();
        long skew = config.getClockSkewSeconds();
        Instant skewPast = Instant.ofEpochSecond(now - skew);
        Instant skewFuture = Instant.ofEpochSecond(now + skew);

        Element conditions = XmlSecurity.directChild(assertion, SAML_ASSERTION_NS, "Conditions");
        if (conditions == null) {
            throw new InvalidToken("missing SAML Conditions");
        }
        if (!conditions.hasAttribute("NotOnOrAfter")) {
            throw new InvalidToken("missing SAML Conditions NotOnOrAfter");
        }
        Instant notOnOrAfter = parseInstant(conditions.getAttribute("NotOnOrAfter"));
        if (!notOnOrAfter.isAfter(skewPast)) {
            throw new InvalidToken("SAML assertion expired");
        }
        if (conditions.hasAttribute("NotBefore")) {
            Instant notBefore = parseInstant(conditions.getAttribute("NotBefore"));
            if (skewFuture.isBefore(notBefore)) {
                throw new InvalidToken("SAML assertion not yet valid");
            }
        }
        boolean audienceMatched = false;
        for (Element restriction : XmlSecurity.directChildren(
                conditions, SAML_ASSERTION_NS, "AudienceRestriction")) {
            for (Element audience : XmlSecurity.directChildren(
                    restriction, SAML_ASSERTION_NS, "Audience")) {
                if (config.getSamlSpEntityId().equals(XmlSecurity.trimmedText(audience))) {
                    audienceMatched = true;
                }
            }
        }
        if (!audienceMatched) {
            throw new InvalidToken("SAML audience mismatch");
        }

        Element subject = XmlSecurity.directChild(assertion, SAML_ASSERTION_NS, "Subject");
        if (subject == null) {
            throw new InvalidToken("missing SAML Subject");
        }
        Element nameIdElement = XmlSecurity.directChild(subject, SAML_ASSERTION_NS, "NameID");
        String nameId = nameIdElement == null ? null : XmlSecurity.trimmedText(nameIdElement);
        if (nameId == null || nameId.isEmpty()) {
            throw new InvalidToken("missing SAML NameID");
        }
        Set<String> inResponseToValues = new LinkedHashSet<>();
        String responseInResponseTo = responseRoot.hasAttribute("InResponseTo")
                ? responseRoot.getAttribute("InResponseTo") : "";
        if (!responseInResponseTo.isEmpty()) {
            inResponseToValues.add(responseInResponseTo);
        }
        for (Element element : XmlSecurity.allElements(subject)) {
            if (!"SubjectConfirmationData".equals(XmlSecurity.localName(element))
                    || !SAML_ASSERTION_NS.equals(element.getNamespaceURI())) {
                continue;
            }
            if (!element.hasAttribute("Recipient")
                    || !acsUrl.equals(element.getAttribute("Recipient"))) {
                throw new InvalidToken("SAML recipient mismatch");
            }
            if (element.hasAttribute("NotOnOrAfter")) {
                Instant confirmationExpiry = parseInstant(element.getAttribute("NotOnOrAfter"));
                if (!confirmationExpiry.isAfter(skewPast)) {
                    throw new InvalidToken("SAML subject confirmation expired");
                }
            }
            if (element.hasAttribute("InResponseTo")) {
                String value = element.getAttribute("InResponseTo");
                if (!value.isEmpty()) {
                    inResponseToValues.add(value);
                }
            }
        }
        if (inResponseToValues.size() > 1) {
            throw new InvalidToken("inconsistent SAML InResponseTo");
        }
        String inResponseTo = inResponseToValues.isEmpty() ? null : inResponseToValues.iterator().next();

        Map<String, String> attributes = new LinkedHashMap<>();
        for (Element statement : XmlSecurity.directChildren(
                assertion, SAML_ASSERTION_NS, "AttributeStatement")) {
            for (Element attribute : XmlSecurity.directChildren(
                    statement, SAML_ASSERTION_NS, "Attribute")) {
                if (!attribute.hasAttribute("Name")) {
                    continue;
                }
                String name = attribute.getAttribute("Name");
                if (name.isEmpty()) {
                    continue;
                }
                Element valueElement = XmlSecurity.directChild(
                        attribute, SAML_ASSERTION_NS, "AttributeValue");
                if (valueElement == null) {
                    continue;
                }
                attributes.put(name, XmlSecurity.trimmedText(valueElement));
            }
        }
        String sid = null;
        for (Element statement : XmlSecurity.directChildren(
                assertion, SAML_ASSERTION_NS, "AuthnStatement")) {
            if (statement.hasAttribute("SessionIndex")) {
                String value = statement.getAttribute("SessionIndex");
                if (!value.isEmpty()) {
                    sid = value;
                    break;
                }
            }
        }
        String userId = attributes.get("userId");
        String usernameAttr = attributes.get("username");
        String subjectValue;
        if (userId != null && !userId.trim().isEmpty()) {
            subjectValue = userId.trim();
        } else if (usernameAttr != null && !usernameAttr.trim().isEmpty()) {
            subjectValue = usernameAttr.trim();
        } else {
            subjectValue = nameId;
        }
        String username = usernameAttr != null && !usernameAttr.trim().isEmpty()
                ? usernameAttr.trim() : nameId;
        Map<String, Object> claims = new LinkedHashMap<>(attributes);
        claims.remove("sid");
        claims.put("sub", subjectValue);
        claims.put("username", username);
        claims.put("preferred_username", username);
        if (attributes.containsKey("displayName")) {
            claims.put("name", attributes.get("displayName"));
        }
        if (attributes.containsKey("email")) {
            claims.put("email", attributes.get("email"));
        }
        if (attributes.containsKey("phone")) {
            claims.put("phone", attributes.get("phone"));
        }
        claims.put("name_id", nameId);
        if (sid != null) {
            claims.put("sid", sid);
        }
        ValidatedAssertion result = new ValidatedAssertion();
        result.responseId = responseId;
        result.assertionId = assertionId;
        result.inResponseTo = inResponseTo;
        result.subject = subjectValue;
        result.sid = sid;
        result.claims = claims;
        return result;
    }

    private static String requiredId(Element element) {
        if (!element.hasAttribute("ID")) {
            throw new InvalidToken("missing SAML ID");
        }
        String id = element.getAttribute("ID");
        if (id == null || id.isEmpty()) {
            throw new InvalidToken("missing SAML ID");
        }
        return id;
    }

    private static Instant parseInstant(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new InvalidToken("invalid SAML timestamp");
        }
        try {
            return Instant.parse(value.trim());
        } catch (RuntimeException e) {
            throw new InvalidToken("invalid SAML timestamp");
        }
    }

    private static int countElementsByLocalName(Element root, String localName) {
        int count = 0;
        for (Element element : XmlSecurity.allElements(root)) {
            if (localName.equals(XmlSecurity.localName(element))) {
                count++;
            }
        }
        return count;
    }

    private static Element directChildByLocalName(Element parent, String localName) {
        if (parent == null) {
            return null;
        }
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element && localName.equals(XmlSecurity.localName(element))) {
                return element;
            }
        }
        return null;
    }

    private static Element findFirstDescendantByLocalName(Element root, String localName) {
        for (Element element : XmlSecurity.allElements(root)) {
            if (localName.equals(XmlSecurity.localName(element))) {
                return element;
            }
        }
        return null;
    }

    private static Element findFirstDescendant(Element root, String namespace, String localName) {
        for (Element element : XmlSecurity.allElements(root)) {
            if (localName.equals(XmlSecurity.localName(element))
                    && namespace.equals(element.getNamespaceURI())) {
                return element;
            }
        }
        return null;
    }

    private static final class ValidatedAssertion {
        String responseId;
        String assertionId;
        String inResponseTo;
        String subject;
        String sid;
        Map<String, Object> claims;
        String redirectAfter = "/";
    }
}
