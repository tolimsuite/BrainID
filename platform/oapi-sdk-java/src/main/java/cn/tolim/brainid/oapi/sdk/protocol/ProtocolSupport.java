package cn.tolim.brainid.oapi.sdk.protocol;

import cn.tolim.brainid.oapi.sdk.crypto.Crypto;
import cn.tolim.brainid.oapi.sdk.crypto.Json;
import cn.tolim.brainid.oapi.sdk.error.InvalidRequest;
import cn.tolim.brainid.oapi.sdk.error.InvalidToken;
import cn.tolim.brainid.oapi.sdk.model.PendingLogin;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Shared protocol validation helpers. */
public final class ProtocolSupport {
    private ProtocolSupport() {
    }

    public static boolean isSafeRedirectAfter(String value) {
        if (value == null || value.isEmpty()) {
            return false;
        }
        if (!value.startsWith("/") || value.startsWith("//")) {
            return false;
        }
        if (value.contains("://") || value.indexOf('\\') >= 0) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c < 0x20 || c == 0x7f) {
                return false;
            }
        }
        return true;
    }

    public static String sanitizeRedirectAfter(String value) {
        return isSafeRedirectAfter(value) ? value : "/";
    }

    public static String stripTrailingSlashes(String value) {
        String result = value;
        while (result.endsWith("/")) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }

    public static void validateIssuer(Map<String, Object> claims, String expectedIssuer) {
        Object issValue = claims.get("iss");
        if (!(issValue instanceof String iss)) {
            throw new InvalidToken("issuer mismatch");
        }
        if (!stripTrailingSlashes(iss).equals(expectedIssuer)) {
            throw new InvalidToken("issuer mismatch");
        }
    }

    public static void validateAudience(Map<String, Object> claims, String expectedAudience) {
        Object audValue = claims.get("aud");
        boolean matched = false;
        if (audValue instanceof String aud) {
            matched = expectedAudience.equals(aud);
        } else if (audValue instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof String aud && expectedAudience.equals(aud)) {
                    matched = true;
                    break;
                }
            }
        }
        if (!matched) {
            throw new InvalidToken("audience mismatch");
        }
    }

    public static Double numericClaim(Map<String, Object> claims, String name) {
        Object value = claims.get(name);
        if (value instanceof Number) {
            return Json.asDouble(value);
        }
        return null;
    }

    public static String pendingCookieHash(String cookieValue) {
        if (cookieValue == null) {
            return null;
        }
        String value = cookieValue.trim();
        if (value.isEmpty()) {
            return null;
        }
        return Crypto.sha256Hex(value);
    }

    /** Require the browser login state cookie to match the pending login binding. */
    public static void verifyPendingStateCookie(PendingLogin pending, String loginStateCookie) {
        String actual = pendingCookieHash(loginStateCookie);
        if (actual == null) {
            throw new InvalidRequest("missing login state cookie");
        }
        if (!Crypto.constantTimeEquals(actual, pending.expectedStateCookieHash())) {
            throw new InvalidRequest("login state cookie mismatch");
        }
    }

    public static String baseContentType(String contentType) {
        if (contentType == null) {
            return "";
        }
        int semicolon = contentType.indexOf(';');
        return (semicolon >= 0 ? contentType.substring(0, semicolon) : contentType)
                .trim().toLowerCase(Locale.ROOT);
    }
}
