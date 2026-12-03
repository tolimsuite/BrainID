package cn.tolim.brainid.communal.crypto.cert;

import cn.tolim.brainid.communal.crypto.codec.HexUtils;
import cn.tolim.brainid.communal.crypto.keystore.KeyStoreType;
import cn.tolim.brainid.communal.crypto.keystore.KeyStoreUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.ClassPathResource;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.cert.X509Certificate;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

class CertSignerTest {

    private static final String PASSWORD = "test-keystore-password";
    private static final String ALIAS = "test-idp";

    @Test
    void signsAndVerifiesWithManagedKey() throws Exception {
        KeyStore keyStore = keyStore();
        X509Certificate certificate = (X509Certificate) keyStore.getCertificate(ALIAS);
        byte[] data = "signed payload".getBytes(StandardCharsets.UTF_8);

        byte[] signature = CertSigner.sign(data, keyStore, ALIAS, PASSWORD);

        assertThat(CertSigner.verifySign(data,
                Base64.getEncoder().encodeToString(signature), certificate)).isTrue();
        assertThat(CertSigner.verifySign("tampered".getBytes(StandardCharsets.UTF_8),
                Base64.getEncoder().encodeToString(signature), certificate)).isFalse();
    }

    @Test
    void signsAndVerifiesHexRoundTrip() throws Exception {
        KeyStore keyStore = keyStore();
        X509Certificate certificate = (X509Certificate) keyStore.getCertificate(ALIAS);
        byte[] data = "hex payload".getBytes(StandardCharsets.UTF_8);

        String signature = CertSigner.sign2Hex(data, keyStore, ALIAS, PASSWORD);

        assertThat(CertSigner.verifyHexSign(HexUtils.bytes2HexString(data), signature, certificate))
                .isTrue();
    }

    @Test
    void signsAndVerifiesFileContent(@TempDir Path directory) throws Exception {
        KeyStore keyStore = keyStore();
        X509Certificate certificate = (X509Certificate) keyStore.getCertificate(ALIAS);
        byte[] data = "file payload".getBytes(StandardCharsets.UTF_8);
        Path file = directory.resolve("payload.txt");
        Files.write(file, data);

        String signature = CertSigner.signFile2HexWithEncrypt(
                file.toString(), keyStore, ALIAS, PASSWORD);

        assertThat(CertSigner.verifyHexSignWithDecrypt(
                HexUtils.bytes2HexString(data), signature, certificate)).isTrue();
    }

    @Test
    void verifiesCertificateValidityAndMatchingPrivateKey() throws Exception {
        KeyStore keyStore = keyStore();
        X509Certificate certificate = (X509Certificate) keyStore.getCertificate(ALIAS);

        assertThat(CertSigner.verifyCertificate(certificate)).isTrue();
        assertThat(CertSigner.verifyCertificate(keyStore, ALIAS, PASSWORD)).isTrue();
    }

    private static KeyStore keyStore() throws Exception {
        return KeyStoreUtil.loadKeyStore(new ClassPathResource("keystore/test-idp.jks"),
                PASSWORD.toCharArray(), KeyStoreType.JKS);
    }
}
