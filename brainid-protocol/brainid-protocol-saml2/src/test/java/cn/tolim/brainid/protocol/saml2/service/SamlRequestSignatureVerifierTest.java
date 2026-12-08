package cn.tolim.brainid.protocol.saml2.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.protocol.saml2.SamlTestCertificates;
import cn.tolim.brainid.protocol.saml2.binding.RedirectBinding;
import cn.tolim.brainid.protocol.saml2.error.SamlErrorCodes;
import cn.tolim.brainid.protocol.saml2.error.SamlRequestException;
import cn.tolim.brainid.protocol.saml2.error.SamlResponderException;
import cn.tolim.brainid.protocol.saml2.signing.SamlSignatureVerifier;
import cn.tolim.brainid.protocol.saml2.signing.XmlSignatures;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SamlRequestSignatureVerifierTest {

    private static final String ENTITY_ID = "https://sp.example.com/metadata";
    private static final String ACS_URL = "https://sp.example.com/acs";

    private CryptoFacade crypto;
    private SamlRequestSignatureVerifier verifier;

    @BeforeEach
    void setUp() {
        crypto = CryptoFacade.create();
        verifier = new SamlRequestSignatureVerifier(crypto, new SamlSignatureVerifier(crypto));
    }

    @AfterEach
    void tearDown() {
        crypto.close();
    }

    @Test
    void importsTheMetadataCertificateAndRejectsABadRedirectSignature() throws Exception {
        SamlClient client = client(List.of(SamlTestCertificates.SP_SIGNING_CERTIFICATE));

        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> verifier.verifyRedirect(
                        client, "SAMLRequest=abc", Base64.getEncoder().encodeToString(new byte[] {1, 2, 3}),
                        XmlSignatures.RSA_SHA256))
                .satisfies(exception -> assertThat(exception.code()).isEqualTo(SamlErrorCodes.SIGNATURE_INVALID));

        X509Certificate certificate = (X509Certificate) CertificateFactory.getInstance("X.509")
                .generateCertificate(new ByteArrayInputStream(
                        Base64.getDecoder().decode(SamlTestCertificates.SP_SIGNING_CERTIFICATE)));
        String keyId = "saml-sp-" + crypto.digests()
                .sha256Hex(certificate.getPublicKey().getEncoded())
                .substring(0, 32);
        assertThat(crypto.signatures().publicKeyJwk(keyId).keyId()).isEqualTo(keyId);
    }

    @Test
    void importsACertificateWhoseBase64ValueIsLineWrapped() throws Exception {
        SamlClient client = client(List.of(wrap(SamlTestCertificates.SP_SIGNING_CERTIFICATE)));

        assertThatExceptionOfType(SamlRequestException.class)
                .isThrownBy(() -> verifier.verifyRedirect(
                        client, "SAMLRequest=abc", Base64.getEncoder().encodeToString(new byte[] {1, 2, 3}),
                        XmlSignatures.RSA_SHA256))
                .satisfies(exception -> assertThat(exception.code()).isEqualTo(SamlErrorCodes.SIGNATURE_INVALID));

        String keyId = keyId(crypto, SamlTestCertificates.SP_SIGNING_CERTIFICATE);
        assertThat(crypto.signatures().publicKeyJwk(keyId).keyId()).isEqualTo(keyId);
    }

    @Test
    void usesTheConfiguredVerificationKeyInsteadOfTheMetadataCertificate() {
        String keyId = crypto.signatures().createRsaKey(2048);
        SamlClient client = new SamlClient(
                42L, ENTITY_ID, ACS_URL, null, keyId, false, List.of("not-a-certificate"), Map.of());
        String rawQuery = "SAMLRequest=abc";
        byte[] signedContent = RedirectBinding.signedContent(rawQuery).getBytes(StandardCharsets.UTF_8);
        String signature = Base64.getEncoder().encodeToString(crypto.signatures().sign(keyId, signedContent));

        verifier.verifyRedirect(client, rawQuery, signature, XmlSignatures.RSA_SHA256);

        assertThat(crypto.signatures().publicKeyJwk(keyId).keyId()).isEqualTo(keyId);
    }

    @Test
    void rejectsASignedMessageWithoutAKeyOrCertificate() {
        SamlClient client = client(List.of());

        assertThatExceptionOfType(SamlResponderException.class)
                .isThrownBy(() -> verifier.verifyRedirect(
                        client, "SAMLRequest=abc", Base64.getEncoder().encodeToString(new byte[] {1, 2, 3}),
                        XmlSignatures.RSA_SHA256))
                .satisfies(exception -> assertThat(exception.code())
                        .isEqualTo(SamlErrorCodes.SIGNATURE_UNVERIFIABLE));
    }

    @Test
    void rejectsAnInvalidCertificate() {
        SamlClient client = client(List.of("not-a-certificate"));

        assertThatExceptionOfType(SamlResponderException.class)
                .isThrownBy(() -> verifier.verifyRedirect(
                        client, "SAMLRequest=abc", Base64.getEncoder().encodeToString(new byte[] {1, 2, 3}),
                        XmlSignatures.RSA_SHA256))
                .satisfies(exception -> assertThat(exception.code())
                        .isEqualTo(SamlErrorCodes.SIGNATURE_UNVERIFIABLE));
    }

    private static SamlClient client(List<String> certificates) {
        return new SamlClient(42L, ENTITY_ID, ACS_URL, null, null, false, certificates, Map.of());
    }

    private static String wrap(String value) {
        StringBuilder wrapped = new StringBuilder(value.length() + value.length() / 64 + 1);
        for (int index = 0; index < value.length(); index++) {
            if (index > 0 && index % 64 == 0) {
                wrapped.append('\n');
            }
            wrapped.append(value.charAt(index));
        }
        return wrapped.toString();
    }

    private static String keyId(CryptoFacade crypto, String certificate) throws Exception {
        X509Certificate parsed = (X509Certificate) CertificateFactory.getInstance("X.509")
                .generateCertificate(new ByteArrayInputStream(Base64.getDecoder().decode(certificate)));
        return "saml-sp-" + crypto.digests()
                .sha256Hex(parsed.getPublicKey().getEncoded())
                .substring(0, 32);
    }
}