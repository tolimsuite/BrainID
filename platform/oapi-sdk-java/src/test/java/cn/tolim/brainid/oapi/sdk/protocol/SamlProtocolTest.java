package cn.tolim.brainid.oapi.sdk.protocol;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import cn.tolim.brainid.oapi.sdk.auth.Auth;
import cn.tolim.brainid.oapi.sdk.config.Config;
import cn.tolim.brainid.oapi.sdk.crypto.PemSupport;
import cn.tolim.brainid.oapi.sdk.crypto.UrlCodec;
import cn.tolim.brainid.oapi.sdk.crypto.XmlSecurity;
import cn.tolim.brainid.oapi.sdk.error.InvalidRequest;
import cn.tolim.brainid.oapi.sdk.error.InvalidToken;
import cn.tolim.brainid.oapi.sdk.error.ServerError;
import cn.tolim.brainid.oapi.sdk.model.AuthResult;
import cn.tolim.brainid.oapi.sdk.model.LoginStartResult;
import cn.tolim.brainid.oapi.sdk.model.Request;
import cn.tolim.brainid.oapi.sdk.model.PendingLogin;
import cn.tolim.brainid.oapi.sdk.model.Session;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.MockResponse;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.MutableClock;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport.TestServer;
import java.io.ByteArrayOutputStream;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.zip.Inflater;
import javax.xml.XMLConstants;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

class SamlProtocolTest {
    private static final String SAML_PROTOCOL_NS = "urn:oasis:names:tc:SAML:2.0:protocol";
    private static final String SAML_ASSERTION_NS = "urn:oasis:names:tc:SAML:2.0:assertion";
    private static final String MD_NS = "urn:oasis:names:tc:SAML:2.0:metadata";
    private static final String DSIG_NS = "http://www.w3.org/2000/09/xmldsig#";
    private static final long CLOCK = TestSupport.SAML_FIXTURE_ISSUE_NOW + 60;

    private static String signedXml;
    private static String signedB64;
    private static String assertionSignedXml;
    private static String assertionSignedB64;
    private static String encryptedXml;
    private static String encryptedB64;
    private static String certPem;
    private static String certB64;
    private static String keyPem;
    private static PrivateKey fixtureKey;
    private static PublicKey fixturePublicKey;
    private static String wrongCertPem;
    private static String wrongKeyPem;

    @BeforeAll
    static void loadFixtures() {
        if (!TestSupport.fixturesAvailable()) {
            return;
        }
        signedXml = TestSupport.readFixture("saml-response-signed.xml");
        signedB64 = TestSupport.readFixture("saml-response-signed.b64").trim();
        assertionSignedXml = TestSupport.readFixture("saml-response-assertion-signed.xml");
        assertionSignedB64 = TestSupport.readFixture("saml-response-assertion-signed.b64").trim();
        encryptedXml = TestSupport.readFixture("saml-response-encrypted.xml");
        encryptedB64 = TestSupport.readFixture("saml-response-encrypted.b64").trim();
        certPem = TestSupport.readFixture("saml-test-cert.pem");
        certB64 = TestSupport.readFixture("saml-test-cert.b64").trim();
        keyPem = TestSupport.readFixture("saml-test-key.pem");
        fixtureKey = PemSupport.parseRsaPrivateKey(keyPem);
        fixturePublicKey = PemSupport.parseCertificate(certPem).getPublicKey();
        wrongCertPem = readResource("wrong-cert.pem");
        wrongKeyPem = readResource("wrong-key.pem");
    }

    private static String readResource(String name) {
        try (java.io.InputStream stream = SamlProtocolTest.class.getClassLoader().getResourceAsStream(name)) {
            if (stream == null) {
                throw new IllegalStateException("missing resource " + name);
            }
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Config fixtureConfig(TestServer server, Consumer<Config.Builder> customizer) {
        Config.Builder builder = TestSupport.samlFixtureConfigBuilder(server)
                .samlIdpCertificate(certPem);
        if (customizer != null) {
            customizer.accept(builder);
        }
        return builder.build();
    }

    private static Auth auth(Config config, MutableClock clock) {
        return TestSupport.auth(config, clock);
    }

    private static void seedPending(Auth auth, long now, String state, String requestId, String redirectAfter) {
        auth.getPendingLoginStore().save(new PendingLogin(
                state, null, null, redirectAfter, now, now + 600, requestId));
    }

    private static void assertFixtureSession(AuthResult result, String redirectAfter) {
        assertEquals(redirectAfter, result.getRedirectAfter());
        Session session = result.getSession();
        assertEquals("user-1", session.getSubject());
        assertEquals("sid-fixture-hash-1", session.getSid());
        assertEquals("", session.getIdToken());
        assertEquals("", session.getAccessToken());
        Map<String, Object> claims = session.getClaims();
        assertEquals("user-1", claims.get("sub"));
        assertEquals("alice", claims.get("username"));
        assertEquals("alice", claims.get("preferred_username"));
        assertEquals("Alice Example", claims.get("name"));
        assertEquals("alice@example.com", claims.get("email"));
        assertEquals("13800000000", claims.get("phone"));
        assertEquals("user-1", claims.get("name_id"));
        assertEquals("sid-fixture-hash-1", claims.get("sid"));
        assertEquals("user-1", claims.get("userId"));
        assertEquals("alice", claims.get("nickName"));
    }

    private static Document parseFixture(String base64) {
        byte[] bytes = Base64.getDecoder().decode(base64.replaceAll("\\s", ""));
        return XmlSecurity.parseXml(new String(bytes, StandardCharsets.UTF_8));
    }

    private static Document parseXmlString(String xml) {
        return XmlSecurity.parseXml(xml);
    }

    private static List<Element> findElements(Element root, String localName) {
        List<Element> result = new ArrayList<>();
        for (Element element : XmlSecurity.allElements(root)) {
            if (localName.equals(XmlSecurity.localName(element))) {
                result.add(element);
            }
        }
        return result;
    }

    private static Element findFirst(Element root, String localName) {
        List<Element> elements = findElements(root, localName);
        return elements.isEmpty() ? null : elements.get(0);
    }

    private static void removeSignatures(Document document) {
        for (Element signature : findElements(document.getDocumentElement(), "Signature")) {
            if (signature.getParentNode() != null) {
                signature.getParentNode().removeChild(signature);
            }
        }
    }

    private static String serialize(Document document) {
        try {
            TransformerFactory factory = TransformerFactory.newInstance();
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_STYLESHEET, "");
            Transformer transformer = factory.newTransformer();
            transformer.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "yes");
            transformer.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
            StringWriter writer = new StringWriter();
            transformer.transform(new DOMSource(document), new StreamResult(writer));
            return writer.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** Test-only enveloped signer mirroring BrainID's response_generator. */
    private static String signEnveloped(Document document, Element target) {
        removeSignatures(document);
        try {
            String canonical = XmlSecurity.exclusiveCanonicalize(target, null, List.of(), false);
            String digest = Base64.getEncoder().encodeToString(
                    MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8)));
            String id = target.getAttribute("ID");
            String signedInfo = "<ds:SignedInfo xmlns:ds=\"" + DSIG_NS + "\">"
                    + "<ds:CanonicalizationMethod Algorithm=\"http://www.w3.org/2001/10/xml-exc-c14n#\">"
                    + "</ds:CanonicalizationMethod>"
                    + "<ds:SignatureMethod Algorithm=\"http://www.w3.org/2001/04/xmldsig-more#rsa-sha256\">"
                    + "</ds:SignatureMethod>"
                    + "<ds:Reference URI=\"#" + XmlSecurity.escapeAttribute(id) + "\">"
                    + "<ds:Transforms>"
                    + "<ds:Transform Algorithm=\"http://www.w3.org/2000/09/xmldsig#enveloped-signature\">"
                    + "</ds:Transform>"
                    + "<ds:Transform Algorithm=\"http://www.w3.org/2001/10/xml-exc-c14n#\">"
                    + "</ds:Transform>"
                    + "</ds:Transforms>"
                    + "<ds:DigestMethod Algorithm=\"http://www.w3.org/2001/04/xmlenc#sha256\">"
                    + "</ds:DigestMethod>"
                    + "<ds:DigestValue>" + digest + "</ds:DigestValue>"
                    + "</ds:Reference></ds:SignedInfo>";
            Signature signer = Signature.getInstance("SHA256withRSA");
            signer.initSign(fixtureKey);
            signer.update(signedInfo.getBytes(StandardCharsets.UTF_8));
            String signature = Base64.getEncoder().encodeToString(signer.sign());
            String signatureXml = "<ds:Signature xmlns:ds=\"" + DSIG_NS + "\">" + signedInfo
                    + "<ds:SignatureValue>" + signature + "</ds:SignatureValue>"
                    + "<ds:KeyInfo><ds:X509Data><ds:X509Certificate>" + certB64
                    + "</ds:X509Certificate></ds:X509Data></ds:KeyInfo></ds:Signature>";
            Document signatureDocument = XmlSecurity.parseXml(signatureXml);
            Node imported = document.importNode(signatureDocument.getDocumentElement(), true);
            Element issuer = XmlSecurity.directChild(target, SAML_ASSERTION_NS, "Issuer");
            if (issuer != null) {
                target.insertBefore(imported, issuer.getNextSibling());
            } else {
                target.insertBefore(imported, target.getFirstChild());
            }
            return serialize(document);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String signedVariant(Consumer<Document> modifier, boolean signResponse) {
        Document document = parseFixture(signedB64);
        removeSignatures(document);
        modifier.accept(document);
        if (signResponse) {
            return signEnveloped(document, document.getDocumentElement());
        }
        Element assertion = XmlSecurity.directChild(
                document.getDocumentElement(), SAML_ASSERTION_NS, "Assertion");
        return signEnveloped(document, assertion);
    }

    private static AuthResult samlCallback(Auth auth, Map<String, String> params) {
        return auth.handleCallback(params, params.get("RelayState"));
    }

    private static AuthResult callbackXml(Auth auth, String xml, String relayState) {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("SAMLResponse", Base64.getEncoder().encodeToString(xml.getBytes(StandardCharsets.UTF_8)));
        if (relayState != null) {
            params.put("RelayState", relayState);
        }
        return samlCallback(auth, params);
    }

    @Test
    void sharedBrainIdFixturesVerifyAndCreateSessions() throws Exception {
        try (TestServer server = new TestServer()) {
            server.route("/connect/jwks",
                    req -> MockResponse.json(200, TestSupport.jwks("k1", fixturePublicKey)));
            Config config = fixtureConfig(server, null);
            MutableClock clock = new MutableClock(CLOCK);
            Auth auth = auth(config, clock);
            seedPending(auth, clock.getSeconds(), "relay-fixture-1", "_req-fixture-1", "/after-saml");
            AuthResult result = samlCallback(auth, Map.of(
                    "SAMLResponse", signedB64, "RelayState", "relay-fixture-1"));
            assertFixtureSession(result, "/after-saml");
            assertNull(auth.getPendingLoginStore().consume("relay-fixture-1"));
            assertNotNull(auth.getSessionStore().findById(result.getSession().getSessionId()));

            // Assertion-only signature fixture (same session store/revocation store).
            seedPending(auth, clock.getSeconds(), "relay-fixture-1", "_req-fixture-1", "/assertion-sig");
            AuthResult assertionResult = samlCallback(auth, Map.of(
                    "SAMLResponse", assertionSignedB64, "RelayState", "relay-fixture-1"));
            assertFixtureSession(assertionResult, "/assertion-sig");

            // Session check and back-channel logout by SAML SessionIndex sid.
            Request checkRequest = Request.builder()
                    .method("GET")
                    .path("/auth/session-check")
                    .header("Cookie", "brainid_session=" + result.getSession().getSessionId())
                    .build();
            assertEquals(200, auth.handleSessionCheck(checkRequest).getStatus());
            Map<String, Object> logoutClaims = new LinkedHashMap<>();
            logoutClaims.put("iss", config.getIssuer());
            logoutClaims.put("aud", List.of(TestSupport.CLIENT_ID));
            logoutClaims.put("iat", clock.getSeconds());
            logoutClaims.put("jti", "saml-logout-jti-1");
            logoutClaims.put("sid", "sid-fixture-hash-1");
            logoutClaims.put("sub", "user-1");
            logoutClaims.put("events", TestSupport.backchannelEvents());
            String logoutToken = TestSupport.logoutToken(fixtureKey, "k1", logoutClaims);
            assertEquals(200, auth.handleLogoutNotification(Request.builder()
                    .method("POST").contentType("application/jwt").body(logoutToken).build()).getStatus());
            assertEquals(401, auth.handleSessionCheck(Request.builder()
                    .method("GET")
                    .path("/auth/session-check")
                    .header("Cookie", "brainid_session=" + assertionResult.getSession().getSessionId())
                    .build()).getStatus());
        }
    }

    @Test
    void encryptedAssertionFixtureDecryptsAndFailsClosed() throws Exception {
        try (TestServer server = new TestServer()) {
            MutableClock clock = new MutableClock(CLOCK);
            Config config = fixtureConfig(server, builder ->
                    builder.samlSpEncryptionPrivateKey(keyPem));
            Auth auth = auth(config, clock);
            seedPending(auth, clock.getSeconds(), "relay-fixture-1", "_req-fixture-1", "/encrypted");
            AuthResult result = samlCallback(auth, Map.of(
                    "SAMLResponse", encryptedB64, "RelayState", "relay-fixture-1"));
            assertFixtureSession(result, "/encrypted");

            // Missing SP encryption private key.
            Config withoutKey = fixtureConfig(server, null);
            Auth authNoKey = auth(withoutKey, clock);
            seedPending(authNoKey, clock.getSeconds(), "relay-fixture-1", "_req-fixture-1", "/x");
            assertThrows(InvalidToken.class, () -> samlCallback(authNoKey, Map.of(
                    "SAMLResponse", encryptedB64, "RelayState", "relay-fixture-1")));

            // Wrong SP encryption private key.
            Config wrongKey = fixtureConfig(server, builder ->
                    builder.samlSpEncryptionPrivateKey(wrongKeyPem));
            Auth authWrongKey = auth(wrongKey, clock);
            seedPending(authWrongKey, clock.getSeconds(), "relay-fixture-1", "_req-fixture-1", "/x");
            assertThrows(InvalidToken.class, () -> samlCallback(authWrongKey, Map.of(
                    "SAMLResponse", encryptedB64, "RelayState", "relay-fixture-1")));

            // Tampered ciphertext.
            Document encryptedDoc = parseFixture(encryptedB64);
            Element firstCipherValue = findFirst(encryptedDoc.getDocumentElement(), "CipherValue");
            firstCipherValue.setTextContent(firstCipherValue.getTextContent() + "AAAA");
            String tamperedXml = serialize(encryptedDoc);
            Auth authTampered = auth(config, clock);
            seedPending(authTampered, clock.getSeconds(), "relay-fixture-1", "_req-fixture-1", "/x");
            assertThrows(InvalidToken.class, () -> callbackXml(
                    authTampered, tamperedXml, "relay-fixture-1"));
        }
    }

    @Test
    void startLoginBuildsSignedRedirectAuthnRequest() throws Exception {
        try (TestServer server = new TestServer()) {
            MutableClock clock = new MutableClock(CLOCK);
            Config config = fixtureConfig(server, builder ->
                    builder.samlSpPrivateKey(keyPem));
            Auth auth = auth(config, clock);
            LoginStartResult start = auth.startLogin("/dash");
            assertTrue(start.getUrl().startsWith("https://auth.example.com/connect/demo-app/login?"));
            String rawQuery = java.net.URI.create(start.getUrl()).getRawQuery();
            int signatureIndex = rawQuery.indexOf("&Signature=");
            assertTrue(signatureIndex > 0);
            String signingInput = rawQuery.substring(0, signatureIndex);
            Map<String, String> query = UrlCodec.parseForm(rawQuery);
            assertEquals(XmlSecurity.RSA_SHA256_URI, query.get("SigAlg"));
            assertEquals(start.getState(), query.get("RelayState"));
            byte[] signatureBytes = Base64.getDecoder().decode(query.get("Signature"));
            Signature verifier = Signature.getInstance("SHA256withRSA");
            verifier.initVerify(fixturePublicKey);
            verifier.update(signingInput.getBytes(StandardCharsets.US_ASCII));
            assertTrue(verifier.verify(signatureBytes));

            String deflated = query.get("SAMLRequest");
            byte[] compressed = Base64.getDecoder().decode(deflated);
            Inflater inflater = new Inflater(true);
            inflater.setInput(compressed);
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[1024];
            while (!inflater.finished()) {
                int count = inflater.inflate(buffer);
                if (count <= 0) {
                    break;
                }
                output.write(buffer, 0, count);
            }
            inflater.end();
            String xml = output.toString(StandardCharsets.UTF_8);
            Document document = XmlSecurity.parseXml(xml);
            Element root = document.getDocumentElement();
            assertEquals("AuthnRequest", XmlSecurity.localName(root));
            assertEquals(SAML_PROTOCOL_NS, root.getNamespaceURI());
            String requestId = root.getAttribute("ID");
            assertTrue(requestId.startsWith("_"));
            assertEquals("2.0", root.getAttribute("Version"));
            assertEquals("2026-12-28T07:07:40Z", root.getAttribute("IssueInstant"));
            assertEquals("https://auth.example.com/connect/demo-app/saml/sso",
                    root.getAttribute("Destination"));
            assertEquals("urn:oasis:names:tc:SAML:2.0:bindings:HTTP-Redirect",
                    root.getAttribute("ProtocolBinding"));
            assertEquals(TestSupport.SAML_ACS_URL, root.getAttribute("AssertionConsumerServiceURL"));
            Element issuer = XmlSecurity.directChild(root, SAML_ASSERTION_NS, "Issuer");
            assertEquals(TestSupport.SAML_SP_ENTITY_ID, XmlSecurity.trimmedText(issuer));
            Element nameIdPolicy = XmlSecurity.directChild(root, SAML_PROTOCOL_NS, "NameIDPolicy");
            assertEquals(Config.DEFAULT_SAML_NAME_ID_FORMAT,
                    nameIdPolicy.getAttribute("Format"));
            assertEquals("true", nameIdPolicy.getAttribute("AllowCreate"));

            PendingLogin pending = auth.getPendingLoginStore().consume(start.getState());
            assertNotNull(pending);
            assertEquals(requestId, pending.getRequestId());
            assertEquals("/dash", pending.getRedirectAfter());
            assertEquals(clock.getSeconds(), pending.getCreatedAt());
            assertEquals(clock.getSeconds() + 600, pending.getExpiresAt());

            // Without SP private key no redirect signature is added; custom name id format works.
            Config unsignedConfig = fixtureConfig(server, builder ->
                    builder.samlNameIdFormat("urn:custom:format"));
            String unsignedUrl = auth(unsignedConfig, clock).startLogin("/ignored").getUrl();
            Map<String, String> unsignedQuery = UrlCodec.parseForm(
                    java.net.URI.create(unsignedUrl).getRawQuery());
            assertFalse(unsignedQuery.containsKey("SigAlg"));
            assertFalse(unsignedQuery.containsKey("Signature"));
            // relay state is a random token, not a deterministic state.
            assertNotNull(unsignedQuery.get("RelayState"));
        }
    }

    @Test
    void tamperedResponseWrongCertificateAndMissingSignatureFail() throws Exception {
        try (TestServer server = new TestServer()) {
            MutableClock clock = new MutableClock(CLOCK);
            Config config = fixtureConfig(server, null);

            // Tamper a signed assertion without re-signing.
            String tampered = signedXml.replace("Alice Example", "Mallory Example");
            Auth auth = auth(config, clock);
            seedPending(auth, clock.getSeconds(), "relay-fixture-1", "_req-fixture-1", "/x");
            assertThrows(InvalidToken.class, () -> samlCallback(auth, Map.of(
                    "SAMLResponse", Base64.getEncoder().encodeToString(tampered.getBytes(StandardCharsets.UTF_8)),
                    "RelayState", "relay-fixture-1")));

            // Wrong configured IdP certificate.
            Config wrongCert = fixtureConfig(server, builder ->
                    builder.samlIdpCertificate(wrongCertPem));
            Auth wrongCertAuth = auth(wrongCert, clock);
            seedPending(wrongCertAuth, clock.getSeconds(), "relay-fixture-1", "_req-fixture-1", "/x");
            assertThrows(InvalidToken.class, () -> samlCallback(wrongCertAuth, Map.of(
                    "SAMLResponse", signedB64, "RelayState", "relay-fixture-1")));

            // Invalid configured certificate.
            Config invalidCert = fixtureConfig(server, builder ->
                    builder.samlIdpCertificate("not-a-certificate"));
            Auth invalidCertAuth = auth(invalidCert, clock);
            seedPending(invalidCertAuth, clock.getSeconds(), "relay-fixture-1", "_req-fixture-1", "/x");
            assertThrows(InvalidToken.class, () -> samlCallback(invalidCertAuth, Map.of(
                    "SAMLResponse", signedB64, "RelayState", "relay-fixture-1")));

            // Missing signature when required -> InvalidToken.
            Document unsignedDoc = parseFixture(signedB64);
            removeSignatures(unsignedDoc);
            String unsignedXml = serialize(unsignedDoc);
            Auth requireSigAuth = auth(config, clock);
            seedPending(requireSigAuth, clock.getSeconds(), "relay-fixture-1", "_req-fixture-1", "/x");
            assertThrows(InvalidToken.class, () -> callbackXml(
                    requireSigAuth, unsignedXml, "relay-fixture-1"));

            // Missing signature allowed when saml_require_signature=false (no cert caller needed).
            Config noSigConfig = fixtureConfig(server, builder ->
                    builder.samlRequireSignature(false));
            Auth noSigAuth = auth(noSigConfig, clock);
            seedPending(noSigAuth, clock.getSeconds(), "relay-fixture-1", "_req-fixture-1", "/unsigned");
            AuthResult unsignedResult = callbackXml(noSigAuth, unsignedXml, "relay-fixture-1");
            assertFixtureSession(unsignedResult, "/unsigned");

            // Multiple signatures -> rejected.
            Document doubleSigDoc = parseFixture(signedB64);
            Element responseRoot = doubleSigDoc.getDocumentElement();
            Element existingSignature = XmlSecurity.directChild(responseRoot, DSIG_NS, "Signature");
            responseRoot.appendChild(existingSignature.cloneNode(true));
            String doubleSigXml = serialize(doubleSigDoc);
            Auth doubleSigAuth = auth(config, clock);
            seedPending(doubleSigAuth, clock.getSeconds(), "relay-fixture-1", "_req-fixture-1", "/x");
            assertThrows(InvalidToken.class, () -> callbackXml(
                    doubleSigAuth, doubleSigXml, "relay-fixture-1"));
        }
    }

    @Test
    void wrappingDuplicateIdsAndMalformedResponsesAreRejected() throws Exception {
        try (TestServer server = new TestServer()) {
            MutableClock clock = new MutableClock(CLOCK);
            Config config = fixtureConfig(server, null);

            // Duplicate Assertion (wrapping attempt).
            Document clonedDoc = parseFixture(signedB64);
            Element responseRoot = clonedDoc.getDocumentElement();
            removeSignatures(clonedDoc);
            Element assertion = XmlSecurity.directChild(responseRoot, SAML_ASSERTION_NS, "Assertion");
            responseRoot.appendChild(assertion.cloneNode(true));
            String clonedXml = serialize(clonedDoc);
            Auth auth1 = auth(config, clock);
            seedPending(auth1, clock.getSeconds(), "relay-fixture-1", "_req-fixture-1", "/x");
            assertThrows(InvalidToken.class, () -> callbackXml(auth1, clonedXml, "relay-fixture-1"));

            // Duplicate ID across Response and Assertion.
            Document duplicateIdDoc = parseFixture(signedB64);
            Element dupResponseRoot = duplicateIdDoc.getDocumentElement();
            removeSignatures(duplicateIdDoc);
            Element dupAssertion = XmlSecurity.directChild(dupResponseRoot, SAML_ASSERTION_NS, "Assertion");
            dupAssertion.setAttribute("ID", dupResponseRoot.getAttribute("ID"));
            String dupIdXml = serialize(duplicateIdDoc);
            Auth auth2 = auth(config, clock);
            seedPending(auth2, clock.getSeconds(), "relay-fixture-1", "_req-fixture-1", "/x");
            assertThrows(InvalidToken.class, () -> callbackXml(auth2, dupIdXml, "relay-fixture-1"));

            // Duplicate ID within the same document (two nested ID attributes with same value).
            Document sameDocDuplicate = parseFixture(signedB64);
            Element sameRoot = sameDocDuplicate.getDocumentElement();
            Element issuer = XmlSecurity.directChild(sameRoot, SAML_ASSERTION_NS, "Issuer");
            issuer.setAttribute("ID", sameRoot.getAttribute("ID"));
            String sameDupXml = serialize(sameDocDuplicate);
            Auth auth3 = auth(config, clock);
            seedPending(auth3, clock.getSeconds(), "relay-fixture-1", "_req-fixture-1", "/x");
            assertThrows(InvalidToken.class, () -> callbackXml(auth3, sameDupXml, "relay-fixture-1"));

            // Missing SAMLResponse / malformed base64 / malformed XML / non-Response root / oversized.
            Auth auth4 = auth(config, clock);
            assertThrows(InvalidRequest.class, () -> samlCallback(auth4, Map.of()));
            assertThrows(InvalidRequest.class, () -> samlCallback(auth4, Map.of("SAMLResponse", "   ")));
            assertThrows(InvalidToken.class, () -> samlCallback(auth4, Map.of("SAMLResponse", "!!!!")));
            assertThrows(InvalidToken.class, () -> samlCallback(auth4, Map.of(
                    "SAMLResponse", Base64.getEncoder().encodeToString("<broken".getBytes(StandardCharsets.UTF_8)))));
            assertThrows(InvalidToken.class, () -> samlCallback(auth4, Map.of(
                    "SAMLResponse", Base64.getEncoder().encodeToString(
                            "<Response xmlns=\"urn:oasis:names:tc:SAML:2.0:protocol\"/>"
                                    .getBytes(StandardCharsets.UTF_8)))));
            byte[] huge = new byte[2 * 1024 * 1024 + 1];
            assertThrows(InvalidToken.class, () -> samlCallback(auth4, Map.of(
                    "SAMLResponse", Base64.getEncoder().encodeToString(huge))));
        }
    }

    @Test
    void claimConditionsAndSubjectValidationRejectInvalidAssertions() throws Exception {
        try (TestServer server = new TestServer()) {
            MutableClock clock = new MutableClock(CLOCK);
            Config config = fixtureConfig(server, null);

            List<Consumer<Document>> invalidModifiers = List.of(
                    doc -> XmlSecurity.directChild(XmlSecurity.directChild(doc.getDocumentElement(),
                            SAML_ASSERTION_NS, "Assertion"), SAML_ASSERTION_NS, "Issuer")
                            .setTextContent("https://evil.example/idp"),
                    doc -> XmlSecurity.directChild(doc.getDocumentElement(),
                            SAML_ASSERTION_NS, "Issuer").setTextContent("https://evil.example/idp"),
                    doc -> doc.getDocumentElement().setAttribute("Destination", "https://evil.example/acs"),
                    doc -> {
                        Element statusCode = findFirst(doc.getDocumentElement(), "StatusCode");
                        statusCode.setAttribute("Value", "urn:oasis:names:tc:SAML:2.0:status:Responder");
                    },
                    doc -> {
                        Element conditions = findFirst(doc.getDocumentElement(), "Conditions");
                        Element audience = findFirst(conditions, "Audience");
                        audience.setTextContent("https://other-sp.example/metadata");
                    },
                    doc -> {
                        Element conditions = findFirst(doc.getDocumentElement(), "Conditions");
                        conditions.removeAttribute("NotOnOrAfter");
                    },
                    doc -> {
                        Element conditions = findFirst(doc.getDocumentElement(), "Conditions");
                        conditions.getParentNode().removeChild(conditions);
                    },
                    doc -> {
                        Element conditions = findFirst(doc.getDocumentElement(), "Conditions");
                        conditions.setAttribute("NotBefore", "2026-12-28T07:09:00.000Z");
                    },
                    doc -> {
                        Element conditions = findFirst(doc.getDocumentElement(), "Conditions");
                        conditions.setAttribute("NotOnOrAfter", "2026-12-28T07:06:00.000Z");
                    },
                    doc -> findFirst(doc.getDocumentElement(), "NameID").setTextContent("  "),
                    doc -> {
                        Element subject = findFirst(doc.getDocumentElement(), "Subject");
                        subject.getParentNode().removeChild(subject);
                    },
                    doc -> findFirst(doc.getDocumentElement(), "SubjectConfirmationData")
                            .setAttribute("Recipient", "https://evil.example/acs"),
                    doc -> findFirst(doc.getDocumentElement(), "SubjectConfirmationData")
                            .setAttribute("NotOnOrAfter", "2026-12-28T07:06:00.000Z"),
                    doc -> {
                        doc.getDocumentElement().setAttribute("InResponseTo", "_wrong-request");
                        findFirst(doc.getDocumentElement(), "SubjectConfirmationData")
                                .setAttribute("InResponseTo", "_wrong-request");
                    },
                    doc -> findFirst(doc.getDocumentElement(), "SubjectConfirmationData")
                            .setAttribute("InResponseTo", "_other-request"),
                    doc -> {
                        Element statusCode = findFirst(doc.getDocumentElement(), "StatusCode");
                        statusCode.getParentNode().getParentNode().removeChild(statusCode.getParentNode());
                    });

            for (Consumer<Document> modifier : invalidModifiers) {
                String xml = signedVariant(modifier, true);
                Auth auth = auth(config, clock);
                seedPending(auth, clock.getSeconds(), "relay-fixture-1", "_req-fixture-1", "/x");
                assertThrows(InvalidToken.class, () -> callbackXml(auth, xml, "relay-fixture-1"));
            }

            // Re-signed response with extra valid attribute is accepted.
            String validModified = signedVariant(doc -> {
                Element assertion = XmlSecurity.directChild(doc.getDocumentElement(),
                        SAML_ASSERTION_NS, "Assertion");
                Element statement = XmlSecurity.directChild(assertion,
                        SAML_ASSERTION_NS, "AttributeStatement");
                Element attribute = doc.createElementNS(SAML_ASSERTION_NS, "saml2:Attribute");
                attribute.setAttribute("Name", "department");
                Element value = doc.createElementNS(SAML_ASSERTION_NS, "saml2:AttributeValue");
                value.setTextContent("engineering");
                attribute.appendChild(value);
                statement.appendChild(attribute);
            }, true);
            Auth validAuth = auth(config, clock);
            seedPending(validAuth, clock.getSeconds(), "relay-fixture-1", "_req-fixture-1", "/modified");
            AuthResult modifiedResult = callbackXml(validAuth, validModified, "relay-fixture-1");
            assertFixtureSession(modifiedResult, "/modified");
            assertEquals("engineering", modifiedResult.getSession().getClaims().get("department"));

            // Expired clock and future NotBefore clock against valid fixture.
            MutableClock expiredClock = new MutableClock(TestSupport.SAML_FIXTURE_ISSUE_NOW + 361);
            Auth expiredAuth = auth(config, expiredClock);
            seedPending(expiredAuth, expiredClock.getSeconds(), "relay-fixture-1",
                    "_req-fixture-1", "/x");
            assertThrows(InvalidToken.class, () -> samlCallback(expiredAuth, Map.of(
                    "SAMLResponse", signedB64, "RelayState", "relay-fixture-1")));

            MutableClock earlyClock = new MutableClock(TestSupport.SAML_FIXTURE_ISSUE_NOW - 120);
            Auth earlyAuth = auth(config, earlyClock);
            seedPending(earlyAuth, earlyClock.getSeconds(), "relay-fixture-1",
                    "_req-fixture-1", "/x");
            assertThrows(InvalidToken.class, () -> samlCallback(earlyAuth, Map.of(
                    "SAMLResponse", signedB64, "RelayState", "relay-fixture-1")));
        }
    }

    @Test
    void inResponseToRelayStateIdpInitiatedAndReplaySemantics() throws Exception {
        try (TestServer server = new TestServer()) {
            MutableClock clock = new MutableClock(CLOCK);
            Config config = fixtureConfig(server, null);

            // RelayState mismatch consumes the pending matched by InResponseTo and fails.
            Auth relayAuth = auth(config, clock);
            seedPending(relayAuth, clock.getSeconds(), "relay-fixture-1", "_req-fixture-1", "/relay");
            assertThrows(InvalidToken.class, () -> samlCallback(relayAuth, Map.of(
                    "SAMLResponse", signedB64, "RelayState", "wrong-relay")));
            assertNull(relayAuth.getPendingLoginStore().consumeByRequestId("_req-fixture-1"));

            // Missing pending for InResponseTo.
            Auth noPendingAuth = auth(config, clock);
            assertThrows(InvalidToken.class, () -> samlCallback(noPendingAuth, Map.of(
                    "SAMLResponse", signedB64, "RelayState", "relay-fixture-1")));

            // Expired pending.
            Auth expiredPendingAuth = auth(config, clock);
            expiredPendingAuth.getPendingLoginStore().save(new PendingLogin(
                    "relay-fixture-1", null, null, "/x",
                    clock.getSeconds() - 601, clock.getSeconds() - 1, "_req-fixture-1"));
            assertThrows(InvalidToken.class, () -> samlCallback(expiredPendingAuth, Map.of(
                    "SAMLResponse", signedB64, "RelayState", "relay-fixture-1")));

            // IdP-initiated (no InResponseTo) with matching RelayState consumes pending and uses redirect_after.
            String idpInitiatedXml = signedVariant(doc -> {
                doc.getDocumentElement().removeAttribute("InResponseTo");
                findFirst(doc.getDocumentElement(), "SubjectConfirmationData")
                        .removeAttribute("InResponseTo");
            }, true);
            Auth idpAuth = auth(config, clock);
            seedPending(idpAuth, clock.getSeconds(), "relay-fixture-1", "unused-request", "/idp-target");
            AuthResult idpResult = callbackXml(idpAuth, idpInitiatedXml, "relay-fixture-1");
            assertFixtureSession(idpResult, "/idp-target");
            assertNull(idpAuth.getPendingLoginStore().consume("relay-fixture-1"));

            // IdP-initiated responses without a pending login are rejected unless opted in.
            Auth strictIdpAuth = auth(config, clock);
            assertThrows(InvalidToken.class,
                    () -> callbackXml(strictIdpAuth, idpInitiatedXml, null));
            Auth strictUnknownAuth = auth(config, clock);
            assertThrows(InvalidToken.class,
                    () -> callbackXml(strictUnknownAuth, idpInitiatedXml, "unknown-relay"));

            Config idpConfig = fixtureConfig(server, b -> b.samlAllowUnsolicited(true));
            // IdP-initiated with unknown RelayState succeeds when opted in, default redirect "/".
            Auth idpUnknownAuth = auth(idpConfig, clock);
            AuthResult unknownRelay = callbackXml(idpUnknownAuth, idpInitiatedXml, "unknown-relay");
            assertFixtureSession(unknownRelay, "/");
            Auth idpNoRelayAuth = auth(idpConfig, clock);
            AuthResult noRelay = callbackXml(idpNoRelayAuth, idpInitiatedXml, null);
            assertFixtureSession(noRelay, "/");

            // Valid replay of the same response ID is rejected even when a fresh pending is seeded.
            Auth replayAuth = auth(config, clock);
            seedPending(replayAuth, clock.getSeconds(), "relay-fixture-1", "_req-fixture-1", "/first");
            assertFixtureSession(samlCallback(replayAuth, Map.of(
                    "SAMLResponse", signedB64, "RelayState", "relay-fixture-1")), "/first");
            seedPending(replayAuth, clock.getSeconds(), "relay-fixture-1", "_req-fixture-1", "/second");
            assertThrows(InvalidToken.class, () -> samlCallback(replayAuth, Map.of(
                    "SAMLResponse", signedB64, "RelayState", "relay-fixture-1")));
        }
    }

    @Test
    void metadataCertificateFetchCacheAndFailures() throws Exception {
        try (TestServer server = new TestServer()) {
            String validMetadata = metadataXml(TestSupport.SAML_IDP_ENTITY_ID, certB64);
            AtomicInteger metadataRequests = new AtomicInteger();
            AtomicReference<String> metadataBody = new AtomicReference<>(validMetadata);
            server.route("/connect/demo-app/saml/metadata", req -> {
                metadataRequests.incrementAndGet();
                return MockResponse.text(200, metadataBody.get(), "application/xml");
            });
            MutableClock clock = new MutableClock(CLOCK);
            Config config = TestSupport.samlFixtureConfigBuilder(server)
                    .jwksCacheTtlSeconds(30)
                    .build();
            Auth auth = auth(config, clock);
            seedPending(auth, clock.getSeconds(), "relay-fixture-1", "_req-fixture-1", "/meta-1");
            assertFixtureSession(samlCallback(auth, Map.of(
                    "SAMLResponse", signedB64, "RelayState", "relay-fixture-1")), "/meta-1");
            assertEquals(1, metadataRequests.get());

            // Second response within cache TTL uses cached metadata certificate.
            seedPending(auth, clock.getSeconds(), "relay-fixture-1", "_req-fixture-1", "/meta-2");
            assertFixtureSession(samlCallback(auth, Map.of(
                    "SAMLResponse", assertionSignedB64, "RelayState", "relay-fixture-1")), "/meta-2");
            assertEquals(1, metadataRequests.get());

            // Cache expiry triggers a refresh; new response variant avoids replay.
            clock.advanceSeconds(31);
            String freshVariant = signedVariant(doc -> {
                doc.getDocumentElement().setAttribute("ID", "_response-meta-refresh");
                Element assertion = XmlSecurity.directChild(doc.getDocumentElement(),
                        SAML_ASSERTION_NS, "Assertion");
                assertion.setAttribute("ID", "_assertion-meta-refresh");
            }, true);
            seedPending(auth, clock.getSeconds(), "relay-fixture-1", "_req-fixture-1", "/meta-3");
            assertFixtureSession(callbackXml(auth, freshVariant, "relay-fixture-1"), "/meta-3");
            assertEquals(2, metadataRequests.get());

            // Entity ID mismatch.
            metadataBody.set(metadataXml("https://other-idp.example/entity", certB64));
            Config mismatchConfig = TestSupport.samlFixtureConfigBuilder(server).build();
            Auth mismatchAuth = auth(mismatchConfig, clock);
            seedPending(mismatchAuth, clock.getSeconds(), "relay-fixture-1", "_req-fixture-1", "/x");
            assertThrows(InvalidToken.class, () -> samlCallback(mismatchAuth, Map.of(
                    "SAMLResponse", assertionSignedB64, "RelayState", "relay-fixture-1")));

            // Missing certificate.
            metadataBody.set("<?xml version=\"1.0\"?><md:EntityDescriptor xmlns:md=\"" + MD_NS
                    + "\" entityID=\"" + TestSupport.SAML_IDP_ENTITY_ID + "\"><md:IDPSSODescriptor/>"
                    + "</md:EntityDescriptor>");
            Auth missingCertAuth = auth(TestSupport.samlFixtureConfigBuilder(server).build(), clock);
            seedPending(missingCertAuth, clock.getSeconds(), "relay-fixture-1", "_req-fixture-1", "/x");
            assertThrows(InvalidToken.class, () -> samlCallback(missingCertAuth, Map.of(
                    "SAMLResponse", assertionSignedB64, "RelayState", "relay-fixture-1")));

            // Invalid certificate content.
            metadataBody.set(metadataXml(TestSupport.SAML_IDP_ENTITY_ID, "not-a-certificate"));
            Auth badCertAuth = auth(TestSupport.samlFixtureConfigBuilder(server).build(), clock);
            seedPending(badCertAuth, clock.getSeconds(), "relay-fixture-1", "_req-fixture-1", "/x");
            assertThrows(InvalidToken.class, () -> samlCallback(badCertAuth, Map.of(
                    "SAMLResponse", assertionSignedB64, "RelayState", "relay-fixture-1")));

            // HTTP error -> ServerError.
            metadataBody.set(validMetadata);
            server.route("/connect/demo-app/saml/metadata",
                    req -> MockResponse.text(503, "down", "text/plain"));
            Auth httpErrorAuth = auth(TestSupport.samlFixtureConfigBuilder(server).build(), clock);
            seedPending(httpErrorAuth, clock.getSeconds(), "relay-fixture-1", "_req-fixture-1", "/x");
            assertThrows(ServerError.class, () -> samlCallback(httpErrorAuth, Map.of(
                    "SAMLResponse", assertionSignedB64, "RelayState", "relay-fixture-1")));

            // Network error -> ServerError.
            Config networkConfig = TestSupport.samlFixtureConfigBuilder(server)
                    .authInternalBaseUrl("http://127.0.0.1:1")
                    .build();
            Auth networkAuth = auth(networkConfig, clock);
            seedPending(networkAuth, clock.getSeconds(), "relay-fixture-1", "_req-fixture-1", "/x");
            assertThrows(ServerError.class, () -> samlCallback(networkAuth, Map.of(
                    "SAMLResponse", assertionSignedB64, "RelayState", "relay-fixture-1")));
        }
    }

    private static String metadataXml(String entityId, String certificateBase64) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<md:EntityDescriptor xmlns:md=\"" + MD_NS + "\" xmlns:ds=\"" + DSIG_NS
                + "\" entityID=\"" + XmlSecurity.escapeAttribute(entityId) + "\">"
                + "<md:IDPSSODescriptor protocolSupportEnumeration=\"" + SAML_PROTOCOL_NS + "\">"
                + "<md:KeyDescriptor use=\"signing\"><ds:KeyInfo><ds:X509Data>"
                + "<ds:X509Certificate>" + certificateBase64 + "</ds:X509Certificate>"
                + "</ds:X509Data></ds:KeyInfo></md:KeyDescriptor>"
                + "</md:IDPSSODescriptor></md:EntityDescriptor>";
    }
}
