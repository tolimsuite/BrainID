package cn.tolim.brainid.communal.crypto.rsa;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class RSAUtilsTest {

    @Test
    public void formatsPublicKeyPem() {
        String pem = RSAUtils.getPublicKeyPEM(new byte[]{1, 2, 3});

        assertThat(pem).startsWith("-----BEGIN PUBLIC KEY-----\n")
                .contains("AQID")
                .endsWith("-----END PUBLIC KEY-----\n");
    }

    @Test
    public void formatsCertificatePem() {
        String pem = RSAUtils.getCertificatePEM(new byte[]{1, 2, 3});

        assertThat(pem).startsWith("-----BEGIN CERTIFICATE-----\n")
                .endsWith("-----END CERTIFICATE-----\n");
    }

    @Test
    public void formatsPrivateKeyPem() {
        String pem = RSAUtils.getPrivateKeyPEM(new byte[]{1, 2, 3});

        assertThat(pem).startsWith("-----BEGIN RSA PRIVATE KEY-----\n")
                .endsWith("-----END RSA PRIVATE KEY-----\n");
    }

    @Test
    public void rejectsNullEncoding() {
        assertThatThrownBy(() -> RSAUtils.getBase64PEM(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must not be null");
    }
}
