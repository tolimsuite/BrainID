package cn.tolim.brainid.communal.crypto.signature;

import java.util.Base64;
import java.util.Objects;

public record RsaPublicKeyJwk(String keyId, String modulus, String exponent) {

    private static final String ALGORITHM = "RS256";
    private static final String KEY_TYPE = "RSA";
    private static final String USE = "sig";

    public RsaPublicKeyJwk {
        Objects.requireNonNull(keyId, "keyId must not be null");
        Objects.requireNonNull(modulus, "modulus must not be null");
        Objects.requireNonNull(exponent, "exponent must not be null");
    }

    public String algorithm() {
        return ALGORITHM;
    }

    public String keyType() {
        return KEY_TYPE;
    }

    public String use() {
        return USE;
    }

    public byte[] modulusBytes() {
        return Base64.getUrlDecoder().decode(modulus);
    }

    public byte[] exponentBytes() {
        return Base64.getUrlDecoder().decode(exponent);
    }
}