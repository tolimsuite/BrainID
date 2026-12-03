package cn.tolim.brainid.communal.crypto.cert;

import cn.tolim.brainid.communal.crypto.keystore.KeyStoreType;
import cn.tolim.brainid.communal.crypto.keystore.KeyStoreUtil;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import javax.security.auth.x500.X500Principal;
import java.io.ByteArrayInputStream;
import java.io.StringReader;
import java.security.KeyStore;
import java.security.cert.X509Certificate;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class X509CertUtilsTest {

    private static final String PASSWORD = "test-keystore-password";
    private static final String ALIAS = "test-idp";

    @Test
    public void extractsCommonName() {
        X500Principal principal = new X500Principal("CN=brainid,O=example");
        assertEquals("brainid", X509CertUtils.getCommonName(principal));
    }

    @Test
    void loadsPemDerAndReaderInputs() throws Exception {
        X509Certificate certificate = certificate();
        String pem = "-----BEGIN CERTIFICATE-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(certificate.getEncoded())
                + "\n-----END CERTIFICATE-----\n";

        assertThat(X509CertUtils.loadCertFromPEM(pem)).isEqualTo(certificate);
        assertThat(X509CertUtils.loadCertFromReader(new StringReader(pem))).isEqualTo(certificate);
        assertThat(X509CertUtils.loadCertFromInputStream(
                new ByteArrayInputStream(certificate.getEncoded()))).isEqualTo(certificate);
        assertThat(X509CertUtils.loadCert(certificate.getEncoded())).isEqualTo(certificate);
        assertThat(X509CertUtils.loadCertFromB64Encoded(
                Base64.getEncoder().encodeToString(certificate.getEncoded())))
                .isEqualTo(certificate);
    }

    @Test
    void encodesCertificatePathFormats() throws Exception {
        X509Certificate certificate = certificate();

        assertThat(X509CertUtils.getCertEncodedDer(certificate))
                .isEqualTo(certificate.getEncoded());
        assertThat(X509CertUtils.getCertEncodedPkcs7(certificate)).isNotEmpty();
        assertThat(X509CertUtils.getCertsEncodedPkcs7(new X509Certificate[]{certificate}))
                .isNotEmpty();
        assertThat(X509CertUtils.getCertEncodedPkiPath(certificate)).isNotEmpty();
        assertThat(X509CertUtils.getCertsEncodedPkiPath(new X509Certificate[]{certificate}))
                .isNotEmpty();
        assertThat(X509CertUtils.orderX509CertChain(new X509Certificate[]{certificate}))
                .containsExactly(certificate);
    }

    @Test
    void verifiesCertificateSignature() throws Exception {
        X509Certificate certificate = certificate();

        assertThat(X509CertUtils.verifyCertificate(certificate, certificate)).isTrue();
    }

    @Test
    void ordersCertificateChainFromRootToLeaf() throws Exception {
        KeyStore chainStore = KeyStoreUtil.loadKeyStore(
                new ClassPathResource("keystore/test-chain.jks"),
                PASSWORD.toCharArray(), KeyStoreType.JKS);
        X509Certificate[] chain = X509CertUtils.convertCertificates(
                chainStore.getCertificateChain("test-leaf"));

        assertThat(chain).hasSize(2);
        assertThat(X509CertUtils.orderX509CertChain(
                new X509Certificate[]{chain[1], chain[0]}))
                .containsExactly(chain[1], chain[0]);
        assertThat(X509CertUtils.verifyCertificate(chain[0], chain[1])).isTrue();
    }

    @Test
    void matchesAndEstablishesTrustFromKeystore() throws Exception {
        X509Certificate certificate = certificate();
        KeyStore keyStore = keyStore();

        assertThat(X509CertUtils.matchCertificate(keyStore, certificate)).isEqualTo(ALIAS);
        assertThat(X509CertUtils.establishTrust(new Object[]{keyStore}, certificate))
                .containsExactly(certificate);
        assertThat(X509CertUtils.getSubjectName(certificate)).contains("CN=test-idp");
        assertThat(X509CertUtils.getIssuerCommonName(certificate)).isEqualTo("test-idp");
        assertThat(X509CertUtils.getNotAfter(certificate)).isNotBlank();
        assertThat(X509CertUtils.getCertificateAlias(certificate)).isEqualTo("test-idp");
    }

    private static X509Certificate certificate() throws Exception {
        return (X509Certificate) keyStore().getCertificate(ALIAS);
    }

    private static KeyStore keyStore() throws Exception {
        return KeyStoreUtil.loadKeyStore(new ClassPathResource("keystore/test-idp-sha256.jks"),
                PASSWORD.toCharArray(), KeyStoreType.JKS);
    }
}
