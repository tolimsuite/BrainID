package cn.tolim.brainid.audit.event;

import cn.tolim.brainid.support.util.JsonUtils;
import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.commons.lang3.StringUtils;

public final class AuditDataSanitizer {

  public static final String REDACTED = "[REDACTED]";

  private static final String UNAVAILABLE = "[UNAVAILABLE]";

  private static final List<String> SENSITIVE_KEY_PARTS =
      List.of(
          "password",
          "passwd",
          "otp",
          "code",
          "token",
          "secret",
          "credential",
          "authorization",
          "cookie",
          "session");

  private static final Pattern JSON_FIELD_PATTERN =
      Pattern.compile(
          "(?i)(\"[^\"]*(?:password|passwd|otp|code|token|secret|credential|authorization|cookie|session)[^\"]*\"\\s*:\\s*)"
              + "(\"(?:\\\\.|[^\"\\\\])*\"|\\{(?:[^{}]|\\{[^{}]*\\})*\\}|\\[[^\\]]*\\]|[^,}\\]]+)");

  private static final Pattern ASSIGNMENT_PATTERN =
      Pattern.compile(
          "(?i)\\b([A-Za-z0-9_.-]*(?:password|passwd|otp|code|token|secret|credential|authorization|cookie|session)[A-Za-z0-9_.-]*)"
              + "(\\s*=\\s*)(\"(?:\\\\.|[^\"\\\\])*\"|'[^']*'|[^\\s,&;]+)");

  private static final Pattern COLON_PATTERN =
      Pattern.compile(
          "(?i)\\b([A-Za-z0-9_.-]*(?:password|passwd|otp|code|token|secret|credential|authorization|cookie|session)[A-Za-z0-9_.-]*)"
              + "\\s*:\\s*(\"[^\"]*\"|'[^']*'|[^\\r\\n,;]+)");

  private AuditDataSanitizer() {}

  public static Map<String, Object> sanitizeParameters(Map<String, Object> parameters) {
    if (parameters == null || parameters.isEmpty()) {
      return Map.of();
    }
    Map<String, Object> sanitized = new LinkedHashMap<>();
    parameters.forEach(
        (key, value) -> sanitized.put(key, sanitizeValue(key, structuredValue(value))));
    return sanitized;
  }

  public static String sanitizeText(String text) {
    if (StringUtils.isBlank(text)) {
      return text;
    }
    try {
      Object decoded = JsonUtils.readValue(text, Object.class);
      if (decoded != null && !(decoded instanceof String)) {
        return JsonUtils.writeValueAsString(sanitizeValue(null, decoded));
      }
    } catch (RuntimeException ignored) {
      return sanitizePlainText(text);
    }
    return sanitizePlainText(text);
  }

  private static String sanitizePlainText(String text) {
    String sanitized =
        JSON_FIELD_PATTERN
            .matcher(text)
            .replaceAll("$1" + Matcher.quoteReplacement("\"" + REDACTED + "\""));
    sanitized =
        ASSIGNMENT_PATTERN
            .matcher(sanitized)
            .replaceAll("$1$2" + Matcher.quoteReplacement("\"" + REDACTED + "\""));
    return COLON_PATTERN
        .matcher(sanitized)
        .replaceAll("$1" + Matcher.quoteReplacement(": " + REDACTED));
  }

  private static Object sanitizeValue(String key, Object value) {
    if (isSensitiveKey(key)) {
      return REDACTED;
    }
    if (value == null || value instanceof Number || value instanceof Boolean) {
      return value;
    }
    if (value instanceof CharSequence text) {
      return sanitizeText(text.toString());
    }
    if (value instanceof Map<?, ?> map) {
      Map<String, Object> sanitized = new LinkedHashMap<>();
      map.forEach(
          (nestedKey, nestedValue) ->
              sanitized.put(
                  String.valueOf(nestedKey),
                  sanitizeValue(String.valueOf(nestedKey), nestedValue)));
      return sanitized;
    }
    if (value instanceof Collection<?> collection) {
      List<Object> sanitized = new ArrayList<>(collection.size());
      collection.forEach(item -> sanitized.add(sanitizeValue(null, item)));
      return sanitized;
    }
    if (value.getClass().isArray()) {
      int length = Array.getLength(value);
      List<Object> sanitized = new ArrayList<>(length);
      for (int i = 0; i < length; i++) {
        sanitized.add(sanitizeValue(null, Array.get(value, i)));
      }
      return sanitized;
    }
    return value;
  }

  private static Object structuredValue(Object value) {
    if (value == null
        || value instanceof CharSequence
        || value instanceof Number
        || value instanceof Boolean
        || value instanceof Character
        || value instanceof Enum<?>) {
      return value;
    }
    try {
      return JsonUtils.convertValue(value, Object.class);
    } catch (RuntimeException ignored) {
      return UNAVAILABLE;
    }
  }

  private static boolean isSensitiveKey(String key) {
    if (StringUtils.isBlank(key)) {
      return false;
    }
    String normalized = key.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    return SENSITIVE_KEY_PARTS.stream().anyMatch(normalized::contains);
  }
}
