package cn.tolim.brainid.communal.crypto;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CryptoFacadeTest {

    @Test
    void prohibitsMd5AndSha1Digests() {
        assertThatThrownBy(() -> CryptoFacade.digestHex("MD4", "abc".getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(CryptoUnavailableException.class)
                .hasMessageContaining("MD4");
        assertThatThrownBy(() -> CryptoFacade.digestHex("MD5", "abc".getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(CryptoUnavailableException.class)
                .hasMessageContaining("MD5");
        assertThatThrownBy(() -> CryptoFacade.digestHex("SHA-1", "abc".getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(CryptoUnavailableException.class)
                .hasMessageContaining("SHA-1");
    }

    @Test
    void prohibitsMd5AndSha1MacsAndSignatures() {
        assertThatThrownBy(() -> CryptoFacade.hmac("HmacMD5", new byte[]{1}, new byte[]{2}))
                .isInstanceOf(CryptoUnavailableException.class)
                .hasMessageContaining("HMAC-MD5");
        assertThatThrownBy(() -> CryptoFacade.hmac("HmacSHA1", new byte[]{1}, new byte[]{2}))
                .isInstanceOf(CryptoUnavailableException.class)
                .hasMessageContaining("HMAC-SHA-1");
        assertThatThrownBy(() -> CryptoFacade.sign("MD5withRSA", new byte[]{1}, new byte[]{2}))
                .isInstanceOf(CryptoUnavailableException.class);
        assertThatThrownBy(() -> CryptoFacade.verifySignature("SHA1withRSA", new byte[]{1},
                new byte[]{2}, new byte[]{3}))
                .isInstanceOf(CryptoUnavailableException.class);
    }

    @Test
    void signsAndVerifiesWithManagedRsaKey() throws Exception {
        KeyPair keyPair = rsaKeyPair(2048);
        byte[] message = "managed rsa signature".getBytes(StandardCharsets.UTF_8);

        byte[] signature = CryptoFacade.sign("SHA256withRSA",
                keyPair.getPrivate().getEncoded(), message);

        assertThat(CryptoFacade.verifySignature("SHA256withRSA",
                keyPair.getPublic().getEncoded(), message, signature)).isTrue();
        assertThat(CryptoFacade.verifySignature("SHA256withRSA",
                keyPair.getPublic(), message, signature)).isTrue();
        assertThat(CryptoFacade.verifySignature("SHA256withRSA",
                keyPair.getPublic().getEncoded(), "tampered".getBytes(StandardCharsets.UTF_8),
                signature)).isFalse();
    }

    @Test
    void rejectsRsaKeysBelowThePolicyMinimum() throws Exception {
        KeyPair keyPair = rsaKeyPair(1024);
        byte[] message = "legacy rsa".getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> CryptoFacade.sign("SHA256withRSA",
                keyPair.getPrivate().getEncoded(), message))
                .isInstanceOf(CryptoUnavailableException.class)
                .hasMessageContaining("2048");
    }

    @Test
    void generatesRsaAndEcSigningKeyPairs() {
        CryptoFacade.GeneratedKeyPair rsa = CryptoFacade.generateSigningKeyPair("RS256");
        assertThat(rsa.privateKeyPem())
                .startsWith("-----BEGIN PRIVATE KEY-----")
                .endsWith("-----END PRIVATE KEY-----\n");
        assertThat(rsa.publicKeyPem()).startsWith("-----BEGIN PUBLIC KEY-----");

        CryptoFacade.GeneratedKeyPair ec = CryptoFacade.generateSigningKeyPair("ES256");
        assertThat(ec.privateKeyPem())
                .startsWith("-----BEGIN PRIVATE KEY-----")
                .endsWith("-----END PRIVATE KEY-----\n");
        assertThat(ec.publicKeyPem()).startsWith("-----BEGIN PUBLIC KEY-----");
        assertThat(ec.privateKeyPem()).isNotEqualTo(rsa.privateKeyPem());
    }

    @Test
    void rejectsUnsupportedSigningKeyAlgorithms() {
        assertThatThrownBy(() -> CryptoFacade.generateSigningKeyPair("HS256"))
                .isInstanceOf(CryptoUnavailableException.class)
                .hasMessageContaining("HS256");
    }

    private static KeyPair rsaKeyPair(int bits) throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(bits);
        return generator.generateKeyPair();
    }
}
