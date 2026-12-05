package cn.tolim.brainid.communal.data.event;

import java.util.Map;

public final class JsonText {

    private JsonText() {
    }

    public static String object(Map<String, ?> values) {
        StringBuilder out = new StringBuilder();
        appendObject(out, values);
        return out.toString();
    }

    public static String quote(String value) {
        StringBuilder out = new StringBuilder();
        appendString(out, value);
        return out.toString();
    }

    static void appendObject(StringBuilder out, Map<?, ?> values) {
        out.append('{');
        boolean first = true;
        for (Map.Entry<?, ?> entry : values.entrySet()) {
            if (!first) {
                out.append(',');
            }
            first = false;
            appendString(out, String.valueOf(entry.getKey()));
            out.append(':');
            appendValue(out, entry.getValue());
        }
        out.append('}');
    }

    static void appendValue(StringBuilder out, Object value) {
        switch (value) {
            case null -> out.append("null");
            case Boolean flag -> out.append(flag);
            case Number number -> out.append(number);
            case String text -> appendString(out, text);
            case Map<?, ?> map -> appendObject(out, map);
            case Iterable<?> items -> {
                out.append('[');
                boolean first = true;
                for (Object item : items) {
                    if (!first) {
                        out.append(',');
                    }
                    first = false;
                    appendValue(out, item);
                }
                out.append(']');
            }
            default -> appendString(out, value.toString());
        }
    }

    private static void appendString(StringBuilder out, String value) {
        out.append('"');
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            switch (character) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                case '\b' -> out.append("\\b");
                case '\f' -> out.append("\\f");
                default -> {
                    if (character < 0x20) {
                        out.append(String.format("\\u%04x", (int) character));
                    } else {
                        out.append(character);
                    }
                }
            }
        }
        out.append('"');
    }
}