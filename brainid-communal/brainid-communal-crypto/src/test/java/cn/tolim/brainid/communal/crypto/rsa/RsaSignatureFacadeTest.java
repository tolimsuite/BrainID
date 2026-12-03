package cn.tolim.brainid.communal.crypto.rsa;

import cn.tolim.brainid.communal.crypto.CryptoUnavailableException;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

final class RsaSignatureFacadeTest {

    private static final String RFC7515_INPUT = "eyJhbGciOiJSUzI1NiJ9"
            + ".eyJpc3MiOiJqb2UiLA0KICJleHAiOjEzMDA4MTkzODAsDQogImh0dHA6Ly9leGFt"
            + "cGxlLmNvbS9pc19yb290Ijp0cnVlfQ";
    private static final String RFC7515_SIGNATURE = "cC4hiUPoj9Eetdgtv3hF80EGrhuB__dz"
            + "ERat0XF9g2VtQgr9PJbu3XOiZj5RZmh7AAuHIm4Bh-0Qc_lF5YKt_O8W2Fp5jujGbds9uJdb"
            + "F9CUAr7t1dnZcAcQjbKBYNX4BAynRFdiuB--f_nZLgrnbyTyWzO75vRK5h6xBArLIARNP"
            + "vkSjtQBMHlb1L07Qe7K0GarZRmB_eSN9383LcOLn6_dO--xi12jzDwusC-eOkHWEsqtFZ"
            + "ESc6BfI7noOPqvhJ1phCnvWh6IeYI2w9QOYEUipUTI8np6LbgGY9Fs98rqVt5AXLIhWk"
            + "WywlVmtVrBp0igcN_IoypGlUPQGe77Rw";

    @Test
    void matchesRfc7515Rs256KnownAnswer() throws IOException {
        RsaSignatureFacade.RsaKeyPair keyPair = RsaSignatureFacade.readKeyPair(
                resource("rsa/rfc7515-private-pkcs1.pem"));

        byte[] signature = RsaSignatureFacade.sign(keyPair.privateKey(), "RS256",
                RFC7515_INPUT.getBytes(StandardCharsets.US_ASCII));

        assertThat(Base64.getUrlEncoder().withoutPadding().encodeToString(signature))
                .isEqualTo(RFC7515_SIGNATURE);
        assertThat(RsaSignatureFacade.verify(keyPair.publicKey(), "RS256",
                RFC7515_INPUT.getBytes(StandardCharsets.US_ASCII), signature)).isTrue();
    }

    @Test
    void acceptsPemDerPkcs1Pkcs8SpkiAndSshFormats() throws IOException {
        byte[] input = "format variants".getBytes(StandardCharsets.UTF_8);
        byte[] privatePkcs1 = resourceBytes("rsa/rfc7515-private-pkcs1.pem");
        RsaSignatureFacade.RsaKeyPair keyPair = RsaSignatureFacade.readKeyPair(privatePkcs1);
        byte[] signature = RsaSignatureFacade.sign(keyPair.privateKey(), "RS256", input);

        RsaSignatureFacade.RsaPrivateKey privatePkcs8Pem = RsaSignatureFacade.readPrivateKey(
                resource("rsa/rfc7515-private-pkcs8.pem"));
        RsaSignatureFacade.RsaPublicKey publicSpkiPem = RsaSignatureFacade.readPublicKey(
                resource("rsa/rfc7515-public-spki.pem"));
        RsaSignatureFacade.RsaPublicKey publicPkcs1Pem = RsaSignatureFacade.readPublicKey(
                resource("rsa/rfc7515-public-pkcs1.pem"));
        RsaSignatureFacade.RsaPublicKey publicSsh = RsaSignatureFacade.readPublicKey(
                resource("rsa/rfc7515-public-ssh.txt"));

        assertThat(RsaSignatureFacade.sign(privatePkcs8Pem, "RS256", input)).containsExactly(signature);
        assertThat(RsaSignatureFacade.verify(publicSpkiPem, "RS256", input, signature)).isTrue();
        assertThat(RsaSignatureFacade.verify(publicPkcs1Pem, "RS256", input, signature)).isTrue();
        assertThat(RsaSignatureFacade.verify(publicSsh, "RS256", input, signature)).isTrue();

        byte[] publicSpkiDer = pemToDer("PUBLIC KEY", resource("rsa/rfc7515-public-spki.pem"));
        byte[] publicPkcs1Der = pemToDer("RSA PUBLIC KEY",
                resource("rsa/rfc7515-public-pkcs1.pem"));
        byte[] privatePkcs8Der = pemToDer("PRIVATE KEY",
                resource("rsa/rfc7515-private-pkcs8.pem"));
        assertThat(RsaSignatureFacade.verify(
                RsaSignatureFacade.readPublicKey(publicSpkiDer), "RS256", input, signature)).isTrue();
        assertThat(RsaSignatureFacade.verify(
                RsaSignatureFacade.readPublicKey(publicPkcs1Der), "RS256", input, signature)).isTrue();
        assertThat(RsaSignatureFacade.sign(
                RsaSignatureFacade.readPrivateKey(privatePkcs8Der), "RS256", input))
                .containsExactly(signature);
    }

    @Test
    void supportsRs384AndRs512() throws IOException {
        RsaSignatureFacade.RsaKeyPair keyPair = RsaSignatureFacade.readKeyPair(
                resource("rsa/rfc7515-private-pkcs1.pem"));
        byte[] input = "rsa digest variants".getBytes(StandardCharsets.UTF_8);

        for (String algorithm : new String[]{"RS384", "RS512"}) {
            byte[] signature = RsaSignatureFacade.sign(keyPair.privateKey(), algorithm, input);
            assertThat(RsaSignatureFacade.verify(keyPair.publicKey(), algorithm, input, signature))
                    .as(algorithm)
                    .isTrue();
        }
    }

    @Test
    void rejectsTamperedPayloadSignatureAndWrongKey() throws IOException {
        RsaSignatureFacade.RsaKeyPair keyPair = RsaSignatureFacade.readKeyPair(
                resource("rsa/rfc7515-private-pkcs1.pem"));
        RsaSignatureFacade.RsaPublicKey otherKey = RsaSignatureFacade.readPublicKey(
                resource("rsa/other-public-spki.pem"));
        byte[] input = "tamper checks".getBytes(StandardCharsets.UTF_8);
        byte[] signature = RsaSignatureFacade.sign(keyPair.privateKey(), "RS256", input);
        byte[] tampered = signature.clone();
        tampered[tampered.length - 1] ^= 1;

        assertThat(RsaSignatureFacade.verify(keyPair.publicKey(), "RS256",
                "changed".getBytes(StandardCharsets.UTF_8), signature)).isFalse();
        assertThat(RsaSignatureFacade.verify(keyPair.publicKey(), "RS256", input, tampered)).isFalse();
        assertThat(RsaSignatureFacade.verify(otherKey, "RS256", input, signature)).isFalse();
    }

    @Test
    void rejectsSha1Md5AndUnknownAlgorithms() throws IOException {
        RsaSignatureFacade.RsaKeyPair keyPair = RsaSignatureFacade.readKeyPair(
                resource("rsa/rfc7515-private-pkcs1.pem"));

        assertThatThrownBy(() -> RsaSignatureFacade.sign(keyPair.privateKey(), "SHA1withRSA",
                new byte[]{1}))
                .isInstanceOf(CryptoUnavailableException.class)
                .hasMessageContaining("SHA1withRSA");
        assertThatThrownBy(() -> RsaSignatureFacade.sign(keyPair.privateKey(), "MD5withRSA",
                new byte[]{1}))
                .isInstanceOf(CryptoUnavailableException.class)
                .hasMessageContaining("MD5withRSA");
        assertThatThrownBy(() -> RsaSignatureFacade.verify(keyPair.publicKey(), "PS256",
                new byte[]{1}, new byte[]{2}))
                .isInstanceOf(CryptoUnavailableException.class)
                .hasMessageContaining("PS256");
    }

    @Test
    void rejectsConflictingPrivateKeyFormats() throws IOException {
        String sshPublicKey = resource("rsa/rfc7515-public-ssh.txt");

        assertThatThrownBy(() -> RsaSignatureFacade.readPrivateKey(sshPublicKey))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("private");
    }

    private static String resource(String path) throws IOException {
        try (InputStream input = RsaSignatureFacadeTest.class.getClassLoader().getResourceAsStream(path)) {
            assertThat(input).as(path).isNotNull();
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static byte[] resourceBytes(String path) throws IOException {
        try (InputStream input = RsaSignatureFacadeTest.class.getClassLoader().getResourceAsStream(path)) {
            assertThat(input).as(path).isNotNull();
            return input.readAllBytes();
        }
    }

    private static byte[] pemToDer(String type, String pem) {
        String body = pem.substring(pem.indexOf("-----BEGIN " + type + "-----")
                        + ("-----BEGIN " + type + "-----").length(),
                pem.indexOf("-----END " + type + "-----"));
        return Base64.getMimeDecoder().decode(body);
    }
}
