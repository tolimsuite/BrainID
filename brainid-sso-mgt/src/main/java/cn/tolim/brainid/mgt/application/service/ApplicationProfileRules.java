package cn.tolim.brainid.mgt.application.service;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;

final class ApplicationProfileRules {

    private static final Set<String> STATUSES = Set.of("active", "disabled");

    private ApplicationProfileRules() {
    }

    static String status(String raw, String fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        String normalized = raw.strip().toLowerCase(Locale.ROOT);
        if (!STATUSES.contains(normalized)) {
            throw invalid("status must be active or disabled");
        }
        return normalized;
    }

    static List<String> normalizeRedirects(List<String> uris) {
        List<String> normalized = uris.stream()
                .map(String::strip)
                .filter(value -> !value.isEmpty())
                .toList();
        if (normalized.isEmpty()) {
            throw invalid("at least one authorized URL is required");
        }
        normalized.forEach(ApplicationProfileRules::requireRedirectUri);
        return normalized;
    }

    static void validateUrls(
            String homeUrl, String oneKeyLoginUrl, String pushUrl, boolean receivePush, boolean pushLogout) {
        if (homeUrl != null && !homeUrl.isBlank()) {
            requireHttpUrl(homeUrl.strip(), "home URL");
        }
        if (oneKeyLoginUrl != null && !oneKeyLoginUrl.isBlank()) {
            String value = oneKeyLoginUrl.strip();
            if (!value.startsWith("/")) {
                requireHttpUrl(value, "one-key login URL");
            }
        }
        if (pushUrl != null && !pushUrl.isBlank()) {
            requireHttpUrl(pushUrl.strip(), "push URL");
        }
        if (receivePush && (pushUrl == null || pushUrl.isBlank())) {
            throw invalid("push URL is required when message delivery is enabled");
        }
        if (pushLogout && !receivePush) {
            throw invalid("single logout delivery requires message delivery");
        }
    }

    static void validateLogo(String logo) {
        if (logo == null || logo.isBlank()) {
            return;
        }
        String value = logo.strip();
        if (!(value.startsWith("data:image/") || value.startsWith("http://") || value.startsWith("https://"))) {
            throw invalid("logo must be an uploaded image or an http(s) URL");
        }
    }

    private static void requireRedirectUri(String value) {
        if (value.indexOf('*') >= 0) {
            boolean valid = value.endsWith("*")
                    && value.indexOf('*') == value.length() - 1
                    && value.length() >= 3;
            if (!valid) {
                throw invalid("wildcard must be the last character: " + value);
            }
            char before = value.charAt(value.length() - 2);
            if (before != '/' && before != ':') {
                throw invalid("wildcard must follow '/' or ':': " + value);
            }
            String base = value.substring(0, value.length() - 1);
            if (!isHttpUrlText(base)) {
                throw invalid("authorized URL must use http or https: " + value);
            }
            return;
        }
        requireHttpUrl(value, "authorized URL");
    }

    private static void requireHttpUrl(String value, String field) {
        try {
            URI uri = new URI(value);
            String scheme = uri.getScheme();
            boolean httpScheme = "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
            if (!httpScheme || uri.getHost() == null || uri.getRawFragment() != null) {
                throw invalid(field + " must be absolute http(s) without fragment: " + value);
            }
        } catch (URISyntaxException e) {
            throw invalid(field + " is not a valid URL: " + value);
        }
    }

    private static boolean isHttpUrlText(String value) {
        return value.startsWith("http://") || value.startsWith("https://");
    }

    private static ValidationException invalid(String message) {
        return new ValidationException(WebErrorCodes.INVALID_REQUEST, message);
    }
}