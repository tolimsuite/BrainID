package cn.tolim.brainid.synchronizer.dingtalk.source;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import cn.tolim.brainid.synchronizer.dingtalk.error.DingTalkCursorException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

public final class DingTalkCursorCodec {

    private static final int VERSION = 1;

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    public String encode(DingTalkSyncCursor cursor) {
        ObjectNode node = jsonMapper.createObjectNode();
        node.put("v", VERSION);
        node.put("run", cursor.runId());
        node.put("d", cursor.departmentIndex());
        node.put("c", cursor.userCursor());
        byte[] payload = jsonMapper.writeValueAsString(node).getBytes(StandardCharsets.UTF_8);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(payload);
    }

    public DingTalkSyncCursor decode(String value) {
        JsonNode node = read(value);
        int version = requiredInt(node, "v");
        if (version != VERSION) {
            throw new DingTalkCursorException(
                    "dingtalk directory cursor version " + version + " is not supported");
        }
        return new DingTalkSyncCursor(
                requiredText(node, "run"),
                requiredInt(node, "d"),
                requiredLong(node, "c"));
    }

    private JsonNode read(String value) {
        byte[] payload;
        try {
            payload = Base64.getUrlDecoder().decode(value);
        } catch (IllegalArgumentException e) {
            throw new DingTalkCursorException("dingtalk directory cursor is not valid base64url", e);
        }
        try {
            return jsonMapper.readTree(payload);
        } catch (JacksonException e) {
            throw new DingTalkCursorException("dingtalk directory cursor is not valid JSON", e);
        }
    }

    private static int requiredInt(JsonNode node, String field) {
        long value = requiredLong(node, field);
        if (value > Integer.MAX_VALUE) {
            throw new DingTalkCursorException(
                    "dingtalk directory cursor field " + field + " is out of range");
        }
        return (int) value;
    }

    private static long requiredLong(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            throw new DingTalkCursorException("dingtalk directory cursor is missing " + field);
        }
        if (!value.isIntegralNumber()) {
            throw new DingTalkCursorException(
                    "dingtalk directory cursor field " + field + " is not an integer");
        }
        long result = value.longValue();
        if (result < 0) {
            throw new DingTalkCursorException(
                    "dingtalk directory cursor field " + field + " must not be negative");
        }
        return result;
    }

    private static String requiredText(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull() || !value.isString() || value.stringValue().isBlank()) {
            throw new DingTalkCursorException(
                    "dingtalk directory cursor field " + field + " must be non-blank text");
        }
        return value.stringValue();
    }
}