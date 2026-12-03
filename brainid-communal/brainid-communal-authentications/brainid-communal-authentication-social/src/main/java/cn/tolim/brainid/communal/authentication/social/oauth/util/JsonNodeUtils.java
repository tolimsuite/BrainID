package cn.tolim.brainid.communal.authentication.social.oauth.util;

import tools.jackson.databind.JsonNode;

public final class JsonNodeUtils {

    private JsonNodeUtils() {
    }

    public static boolean containsKey(JsonNode jsonNode, String fieldName) {
        return jsonNode != null && jsonNode.hasNonNull(fieldName);
    }

    public static String findStringValue(JsonNode jsonNode, String fieldName) {
        if (jsonNode == null) {
            return null;
        }
        JsonNode value = jsonNode.findValue(fieldName);
        if (value == null || value.isNull()) {
            return null;
        }
        if (value.isString()) {
            return value.asString();
        }
        return value.isNumber() || value.isBoolean() ? value.toString() : null;
    }

    public static boolean findBooleanValue(JsonNode jsonNode, String fieldName) {
        if (jsonNode == null) {
            return false;
        }
        JsonNode value = jsonNode.findValue(fieldName);
        return value != null && !value.isNull() && value.isBoolean() && value.asBoolean();
    }

    public static int findIntValue(JsonNode jsonNode, String fieldName) {
        if (jsonNode == null) {
            return 0;
        }
        JsonNode value = jsonNode.findValue(fieldName);
        return value != null && !value.isNull() && value.isInt() ? value.asInt() : 0;
    }

    public static long findLongValue(JsonNode jsonNode, String fieldName) {
        if (jsonNode == null) {
            return 0L;
        }
        JsonNode value = jsonNode.findValue(fieldName);
        return value != null && !value.isNull() && value.isLong() ? value.asLong() : 0L;
    }

    public static JsonNode findObjectNode(JsonNode jsonNode, String fieldName) {
        if (jsonNode == null) {
            return null;
        }
        JsonNode value = jsonNode.findValue(fieldName);
        return value != null && value.isObject() ? value : null;
    }

    public static JsonNode findArrayNode(JsonNode jsonNode, String fieldName) {
        if (jsonNode == null) {
            return null;
        }
        JsonNode value = jsonNode.findValue(fieldName);
        return value != null && value.isArray() ? value : null;
    }
}
