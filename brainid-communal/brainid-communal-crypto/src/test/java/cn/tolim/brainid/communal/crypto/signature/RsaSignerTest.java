package cn.tolim.brainid.communal.crypto.signature;

import cn.tolim.brainid.communal.crypto.CryptoUnavailableException;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public final class RsaSignerTest {

    private final RsaSigner signer = new RsaSigner();

    @Test
    void signsAndVerifiesWithManagedKeyMaterial() throws Exception {
        KeyPair keyPair = rsaKeyPair();
        byte[] data = "rsa signer payload".getBytes(StandardCharsets.UTF_8);

        byte[] signature = signer.sign(data, keyPair.getPrivate().getEncoded());

        assertThat(signer.verify(data, keyPair.getPublic().getEncoded(), signature)).isTrue();
        assertThat(signer.verify("tampered".getBytes(StandardCharsets.UTF_8),
                keyPair.getPublic().getEncoded(), signature)).isFalse();
    }

    @Test
    void signsAndVerifiesBase64Values() throws Exception {
        KeyPair keyPair = rsaKeyPair();
        String data = "base64 rsa payload";

        String sign = signer.signB64(data,
                Base64.getEncoder().encodeToString(keyPair.getPrivate().getEncoded()));

        assertThat(signer.verifyB64(data,
                Base64.getEncoder().encodeToString(keyPair.getPublic().getEncoded()), sign))
                .isTrue();
    }

    @Test
    void rejectsProhibitedRsaDigests() {
        assertThatThrownBy(() -> signer.sign(new byte[]{1}, new byte[]{2}, "MD5withRSA"))
                .isInstanceOf(CryptoUnavailableException.class);
        assertThatThrownBy(() -> signer.verify(new byte[]{1}, new byte[]{2}, new byte[]{3},
                "SHA1withRSA"))
                .isInstanceOf(CryptoUnavailableException.class);
    }

    private static KeyPair rsaKeyPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        return generator.generateKeyPair();
    }
}
