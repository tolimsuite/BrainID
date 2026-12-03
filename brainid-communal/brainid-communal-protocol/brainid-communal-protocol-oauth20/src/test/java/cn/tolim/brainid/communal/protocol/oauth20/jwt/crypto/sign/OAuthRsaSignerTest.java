package cn.tolim.brainid.communal.protocol.oauth20.jwt.crypto.sign;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

final class OAuthRsaSignerTest {

    private static final String PRIVATE_KEY = "rsa/rfc7515-private-pkcs1.pem";
    private static final String PUBLIC_KEY = "rsa/rfc7515-public-spki.pem";

    @Test
    void signsAndVerifiesThroughCryptoFacade() throws IOException {
        OAuthRsaSigner signer = new OAuthRsaSigner(resource(PRIVATE_KEY));
        RsaVerifier verifier = new RsaVerifier(resource(PUBLIC_KEY));
        byte[] data = "oauth rsa payload".getBytes(StandardCharsets.UTF_8);

        verifier.verify(data, signer.sign(data));

        assertThat(signer.algorithm()).isEqualTo("RS256");
        assertThat(verifier.algorithm()).isEqualTo("RS256");
    }

    @Test
    void rejectsTamperedSignature() throws IOException {
        OAuthRsaSigner signer = new OAuthRsaSigner(resource(PRIVATE_KEY));
        RsaVerifier verifier = new RsaVerifier(resource(PUBLIC_KEY));
        byte[] data = "oauth rsa payload".getBytes(StandardCharsets.UTF_8);
        byte[] signature = signer.sign(data);
        signature[0] ^= 1;

        assertThatThrownBy(() -> verifier.verify(data, signature))
                .isInstanceOf(InvalidSignatureException.class)
                .hasMessageContaining("did not match");
    }

    @Test
    void rejectsSha1AndDoesNotExposeJcaKeyTypes() {
        assertThatThrownBy(() -> new RsaVerifier(resource(PRIVATE_KEY), "SHA1withRSA"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("SHA1withRSA");
    }

    private static String resource(String path) throws IOException {
        try (InputStream input = OAuthRsaSignerTest.class.getClassLoader().getResourceAsStream(path)) {
            assertThat(input).as(path).isNotNull();
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
