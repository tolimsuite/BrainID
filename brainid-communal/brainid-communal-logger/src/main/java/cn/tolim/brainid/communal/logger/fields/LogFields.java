package cn.tolim.brainid.communal.logger.fields;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.StringJoiner;
import java.util.regex.Pattern;

public final class LogFields {

    private static final Pattern KEY_PATTERN = Pattern.compile("[a-zA-Z][a-zA-Z0-9_]*");

    private final Map<String, String> fields = new LinkedHashMap<>();

    public static LogFields of() {
        return new LogFields();
    }

    public LogFields with(String key, Object value) {
        if (key == null || !KEY_PATTERN.matcher(key).matches()) {
            throw new IllegalArgumentException(
                    "field key must start with a letter and contain only letters, digits, or underscores: " + key);
        }
        fields.put(key, renderValue(value));
        return this;
    }

    public String text() {
        StringJoiner joiner = new StringJoiner(" ");
        fields.forEach((key, value) -> joiner.add(key + "=" + value));
        return joiner.toString();
    }

    private static String renderValue(Object value) {
        String text = String.valueOf(value);
        if (!needsQuoting(text)) {
            return text;
        }
        return '"' + escape(text) + '"';
    }

    // Escaping line breaks and control characters stops a crafted value from forging extra log lines.
    private static boolean needsQuoting(String text) {
        return text.chars().anyMatch(ch -> ch == '"' || ch == '\\'
                || Character.isWhitespace(ch) || Character.isSpaceChar(ch) || Character.isISOControl(ch));
    }

    private static String escape(String text) {
        StringBuilder escaped = new StringBuilder(text.length() + 8);
        for (int index = 0; index < text.length(); index++) {
            appendEscaped(escaped, text.charAt(index));
        }
        return escaped.toString();
    }

    private static void appendEscaped(StringBuilder escaped, char ch) {
        switch (ch) {
            case '\\' -> escaped.append("\\\\");
            case '"' -> escaped.append("\\\"");
            case '\n' -> escaped.append("\\n");
            case '\r' -> escaped.append("\\r");
            case '\t' -> escaped.append("\\t");
            default -> {
                if (Character.isISOControl(ch)) {
                    appendUnicodeEscape(escaped, ch);
                } else {
                    escaped.append(ch);
                }
            }
        }
    }

    private static void appendUnicodeEscape(StringBuilder escaped, char ch) {
        String hex = Integer.toHexString(ch);
        escaped.append("\\u");
        escaped.append("0".repeat(4 - hex.length())).append(hex);
    }

    private LogFields() {
    }
}