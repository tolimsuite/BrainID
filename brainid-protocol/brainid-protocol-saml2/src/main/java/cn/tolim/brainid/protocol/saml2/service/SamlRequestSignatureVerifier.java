package cn.tolim.brainid.protocol.saml2.service;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Objects;

import cn.tolim.brainid.communal.crypto.error.CryptoException;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.protocol.saml2.binding.RedirectBinding;
import cn.tolim.brainid.protocol.saml2.error.SamlErrorCodes;
import cn.tolim.brainid.protocol.saml2.error.SamlRequestException;
import cn.tolim.brainid.protocol.saml2.error.SamlResponderException;
import cn.tolim.brainid.protocol.saml2.error.SamlStatus;
import cn.tolim.brainid.protocol.saml2.signing.SamlSignatureVerifier;
import cn.tolim.brainid.protocol.saml2.signing.XmlSignatures;
import org.w3c.dom.Element;

public final class SamlRequestSignatureVerifier {

    private static final String CERTIFICATE_KEY_PREFIX = "saml-sp-";
    private static final int KEY_DIGEST_LENGTH = 32;

    private final CryptoFacade crypto;
    private final SamlSignatureVerifier xmlVerifier;

    public SamlRequestSignatureVerifier(CryptoFacade crypto, SamlSignatureVerifier xmlVerifier) {
        this.crypto = Objects.requireNonNull(crypto, "crypto must not be null");
        this.xmlVerifier = Objects.requireNonNull(xmlVerifier, "xmlVerifier must not be null");
    }

    public void verifyRedirect(SamlClient client, String rawQuery, String signature, String sigAlg) {
        List<String> keyIds = verificationKeyIds(client);
        if (rawQuery == null || rawQuery.isBlank()) {
            throw new SamlResponderException(
                    SamlErrorCodes.SIGNATURE_UNVERIFIABLE,
                    "the redirect binding signature cannot be verified without the raw query string");
        }
        if (!XmlSignatures.RSA_SHA256.equals(sigAlg)) {
            throw invalidSignature("unsupported XML signature algorithm: " + sigAlg);
        }
        byte[] signatureValue;
        try {
            signatureValue = Base64.getDecoder().decode(signature);
        } catch (IllegalArgumentException e) {
            throw invalidSignature("the redirect binding signature is not valid base64");
        }
        byte[] signedContent = RedirectBinding.signedContent(rawQuery).getBytes(StandardCharsets.UTF_8);
        for (String keyId : keyIds) {
            if (crypto.signatures().verify(keyId, signedContent, signatureValue)) {
                return;
            }
        }
        throw invalidSignature("the redirect binding signature does not match the request");
    }

    public void verifyXml(SamlClient client, Element signedElement) {
        for (String keyId : verificationKeyIds(client)) {
            if (xmlVerifier.verify(signedElement, keyId)) {
                return;
            }
        }
        throw invalidSignature("the XML signature of the SAML message is not valid");
    }

    private List<String> verificationKeyIds(SamlClient client) {
        String keyId = client.verifyKeyId();
        if (keyId != null && !keyId.isBlank()) {
            return List.of(keyId);
        }
        List<String> keyIds = new ArrayList<>();
        for (String certificate : client.verifyCertificates()) {
            keyIds.add(importCertificate(client, certificate));
        }
        if (keyIds.isEmpty()) {
            throw new SamlResponderException(
                    SamlErrorCodes.SIGNATURE_UNVERIFIABLE,
                    "SAML client " + client.clientId() + " sent a signed message but has neither a verification"
                            + " key configured in the " + SamlClient.VERIFY_KEY_ID_ATTRIBUTE
                            + " attribute nor a signing certificate in its metadata");
        }
        return keyIds;
    }

    private String importCertificate(SamlClient client, String certificate) {
        byte[] certificateDer;
        try {
            certificateDer = Base64.getDecoder().decode(stripWhitespace(certificate));
        } catch (IllegalArgumentException e) {
            throw new SamlResponderException(
                    SamlErrorCodes.SIGNATURE_UNVERIFIABLE,
                    "SAML client " + client.clientId() + " has a signing certificate that is not valid base64", e);
        }
        byte[] subjectPublicKeyInfo = publicKeyInfo(client, certificateDer);
        String keyId = CERTIFICATE_KEY_PREFIX
                + crypto.digests().sha256Hex(subjectPublicKeyInfo).substring(0, KEY_DIGEST_LENGTH);
        try {
            crypto.signatures().ensureRsaPublicKey(keyId, subjectPublicKeyInfo);
        } catch (CryptoException e) {
            throw new SamlResponderException(
                    SamlErrorCodes.SIGNATURE_UNVERIFIABLE,
                    "the signing certificate of SAML client " + client.clientId() + " cannot be imported", e);
        }
        return keyId;
    }

    // metadata commonly wraps certificate values across lines, which the basic base64 decoder rejects
    private static String stripWhitespace(String value) {
        StringBuilder normalized = new StringBuilder(value.length());
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            if (!Character.isWhitespace(character)) {
                normalized.append(character);
            }
        }
        return normalized.toString();
    }

    // certificate parsing is not a cryptographic operation; verification still goes through spissatus
    private static byte[] publicKeyInfo(SamlClient client, byte[] certificateDer) {
        try {
            CertificateFactory factory = CertificateFactory.getInstance("X.509");
            X509Certificate certificate = (X509Certificate) factory.generateCertificate(
                    new ByteArrayInputStream(certificateDer));
            return certificate.getPublicKey().getEncoded();
        } catch (CertificateException e) {
            throw new SamlResponderException(
                    SamlErrorCodes.SIGNATURE_UNVERIFIABLE,
                    "the signing certificate of SAML client " + client.clientId() + " is not a valid X.509"
                            + " certificate", e);
        }
    }

    private static SamlRequestException invalidSignature(String message) {
        return new SamlRequestException(SamlErrorCodes.SIGNATURE_INVALID, SamlStatus.REQUESTER, message);
    }
}