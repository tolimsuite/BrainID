package cn.tolim.brainid.platform.sdk.oidc;

import java.security.SecureRandom;
import java.util.Base64;

public final class OidcRandom {

    private static final SecureRandom RANDOM = new SecureRandom();

    private OidcRandom() {
    }

    public static String state() {
        return randomValue();
    }

    public static String nonce() {
        return randomValue();
    }

    private static String randomValue() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
