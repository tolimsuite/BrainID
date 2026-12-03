package cn.tolim.brainid.platform.sdk.oidc;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.regex.Pattern;

public final class Pkce {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Pattern VERIFIER =
            Pattern.compile("^[A-Za-z0-9\\-._~]{43,128}$");

    private Pkce() {
    }

    public static String generateCodeVerifier() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public static String codeChallengeS256(String codeVerifier) {
        if (codeVerifier == null || !VERIFIER.matcher(codeVerifier).matches()) {
            throw new IllegalArgumentException(
                    "codeVerifier must match ^[A-Za-z0-9-._~]{43,128}$");
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(codeVerifier.getBytes(StandardCharsets.US_ASCII));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }
}
