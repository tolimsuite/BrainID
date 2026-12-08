package cn.tolim.brainid.mgt.monitor.service;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

public final class ApiRequestPayloads {

    private static final int MAX_PREVIEW_CHARS = 1024;
    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private static final Set<String> SENSITIVE_KEYS = Set.of(
            "password", "passwd", "pwd", "secret", "clientsecret", "token", "tokenvalue",
            "accesstoken", "refreshtoken", "idtoken", "authorization", "cookie", "session",
            "sessionid", "sessiontoken", "credential", "credentials", "csrf", "xsrf",
            "captcha", "ticket", "jwt");

    private static final Set<String> REQUEST_SENSITIVE_KEYS = Set.of("code");

    private static final Pattern TEXT_SECRET = Pattern.compile(
            "(?i)((?:password|passwd|pwd|secret|token|access_?token|refresh_?token|authorization"
                    + "|cookie|session|credential|captcha|ticket|code)\\s*[\"']?\\s*[:=]\\s*)"
                    + "(\"[^\"]*\"|'[^']*'|[^&,\\s}]+)");

    private ApiRequestPayloads() {
    }

    public static String request(String body) {
        return sanitize(body, true);
    }

    public static String response(String body) {
        return sanitize(body, false);
    }

    private static String sanitize(String body, boolean request) {
        if (body == null || body.isBlank()) {
            return null;
        }
        String masked;
        try {
            JsonNode root = MAPPER.readTree(body);
            masked = MAPPER.writeValueAsString(mask(root, request));
        } catch (JacksonException | IllegalArgumentException e) {
            masked = TEXT_SECRET.matcher(body).replaceAll("$1***");
        }
        return truncate(masked);
    }

    private static JsonNode mask(JsonNode node, boolean request) {
        if (node.isObject()) {
            ObjectNode masked = MAPPER.createObjectNode();
            node.propertyStream().forEach(entry -> {
                if (isSensitive(entry.getKey(), request)) {
                    masked.put(entry.getKey(), "***");
                } else {
                    masked.set(entry.getKey(), mask(entry.getValue(), request));
                }
            });
            return masked;
        }
        if (node.isArray()) {
            ArrayNode masked = MAPPER.createArrayNode();
            node.values().forEach(value -> masked.add(mask(value, request)));
            return masked;
        }
        return node;
    }

    private static boolean isSensitive(String key, boolean request) {
        String normalized = key.toLowerCase(Locale.ROOT).replace("_", "").replace("-", "");
        return SENSITIVE_KEYS.contains(normalized)
                || (request && REQUEST_SENSITIVE_KEYS.contains(normalized));
    }

    private static String truncate(String value) {
        return value.length() <= MAX_PREVIEW_CHARS
                ? value
                : value.substring(0, MAX_PREVIEW_CHARS) + "…";
    }
}