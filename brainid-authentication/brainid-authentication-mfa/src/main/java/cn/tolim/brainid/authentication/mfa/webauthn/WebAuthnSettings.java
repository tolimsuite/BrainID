package cn.tolim.brainid.authentication.mfa.webauthn;

import java.net.URI;
import java.time.Duration;
import java.util.Locale;
import java.util.regex.Pattern;

public record WebAuthnSettings(
        String rpId,
        String rpName,
        String origin,
        Duration timeout,
        boolean userVerificationRequired,
        Duration challengeTtl) {

    private static final Pattern RP_ID = Pattern.compile("[a-z0-9]([a-z0-9-]*[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)*");
    private static final Pattern IPV4 = Pattern.compile("\\d{1,3}(\\.\\d{1,3}){3}");
    private static final String LOOPBACK = "localhost";
    private static final Duration MAX_TIMEOUT = Duration.ofMinutes(10);
    private static final Duration MAX_CHALLENGE_TTL = Duration.ofMinutes(30);

    public WebAuthnSettings {
        rpId = requireRpId(rpId);
        rpName = requireText(rpName, "rpName");
        origin = requireOrigin(origin, rpId);
        timeout = requireTimeout(timeout);
        challengeTtl = requireChallengeTtl(challengeTtl);
    }

    public long timeoutMillis() {
        return timeout.toMillis();
    }

    private static String requireRpId(String rpId) {
        String normalized = requireText(rpId, "rpId").toLowerCase(Locale.ROOT);
        if (!RP_ID.matcher(normalized).matches() || IPV4.matcher(normalized).matches()) {
            throw new IllegalArgumentException("rpId must be a host name without scheme or port but was " + rpId);
        }
        return normalized;
    }

    private static String requireOrigin(String origin, String rpId) {
        String normalized = requireText(origin, "origin");
        URI uri;
        try {
            uri = URI.create(normalized);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("origin must be an absolute URL but was " + normalized, e);
        }
        String scheme = uri.getScheme();
        String host = uri.getHost();
        boolean httpScheme = "http".equals(scheme) || "https".equals(scheme);
        if (!httpScheme || host == null || host.isBlank()) {
            throw new IllegalArgumentException("origin must be an http or https URL with a host but was " + normalized);
        }
        if (uri.getRawUserInfo() != null || uri.getRawQuery() != null || uri.getRawFragment() != null) {
            throw new IllegalArgumentException("origin must not carry user info, a query, or a fragment: " + normalized);
        }
        if (uri.getRawPath() != null && !uri.getRawPath().isEmpty() && !"/".equals(uri.getRawPath())) {
            throw new IllegalArgumentException("origin must not carry a path: " + normalized);
        }
        String originHost = host.toLowerCase(Locale.ROOT);
        if ("http".equals(scheme) && !LOOPBACK.equals(originHost)) {
            throw new IllegalArgumentException("origin must use https unless it targets localhost: " + normalized);
        }
        if (!originHost.equals(rpId) && !originHost.endsWith("." + rpId)) {
            throw new IllegalArgumentException("origin host " + originHost + " is not part of rpId " + rpId);
        }
        return normalized;
    }

    private static Duration requireTimeout(Duration timeout) {
        if (timeout == null || timeout.isZero() || timeout.isNegative() || timeout.compareTo(MAX_TIMEOUT) > 0) {
            throw new IllegalArgumentException(
                    "timeout must be between 1ms and " + MAX_TIMEOUT + " but was " + timeout);
        }
        if (timeout.toMillis() < 1) {
            throw new IllegalArgumentException("timeout must be at least 1ms but was " + timeout);
        }
        return timeout;
    }

    private static Duration requireChallengeTtl(Duration challengeTtl) {
        if (challengeTtl == null
                || challengeTtl.isZero()
                || challengeTtl.isNegative()
                || challengeTtl.compareTo(MAX_CHALLENGE_TTL) > 0
                || challengeTtl.toMillis() < 1) {
            throw new IllegalArgumentException(
                    "challengeTtl must be between 1ms and " + MAX_CHALLENGE_TTL + " but was " + challengeTtl);
        }
        return challengeTtl;
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return value.strip();
    }
}