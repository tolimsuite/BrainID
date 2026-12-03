package cn.tolim.brainid.communal.crypto.rsa;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

public final class RSAUtils {

    public static final String KEY_ALGORTHM = "RSA";

    public static final String LINE_SEPARATOR = "\n";

    public static final int PEM_ARRAY_SIZE = 64;

    private RSAUtils() {
    }

    public static String getPublicKeyPEM(byte[] encoded) {
        return "-----BEGIN PUBLIC KEY-----" + LINE_SEPARATOR
                + getBase64PEM(encoded) + LINE_SEPARATOR
                + "-----END PUBLIC KEY-----" + LINE_SEPARATOR;
    }

    public static String getPrivateKeyPEM(byte[] encoded) {
        return "-----BEGIN RSA PRIVATE KEY-----" + LINE_SEPARATOR
                + getBase64PEM(encoded) + LINE_SEPARATOR
                + "-----END RSA PRIVATE KEY-----" + LINE_SEPARATOR;
    }

    public static String getCertificatePEM(byte[] encoded) {
        return "-----BEGIN CERTIFICATE-----" + LINE_SEPARATOR
                + getBase64PEM(encoded) + LINE_SEPARATOR
                + "-----END CERTIFICATE-----" + LINE_SEPARATOR;
    }

    public static String getBase64PEM(byte[] encoded) {
        if (encoded == null) {
            throw new IllegalArgumentException("Encoded key must not be null");
        }
        return Base64.getMimeEncoder(PEM_ARRAY_SIZE, LINE_SEPARATOR.getBytes(StandardCharsets.UTF_8))
                .encodeToString(encoded);
    }
}
