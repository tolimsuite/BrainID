package cn.tolim.brainid.synchronizer.feishu.source;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import cn.tolim.brainid.synchronizer.feishu.error.FeishuCursorException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

public final class FeishuCursorCodec {

    private static final int VERSION = 1;

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    public String encode(FeishuSyncCursor cursor) {
        ObjectNode node = jsonMapper.createObjectNode();
        node.put("v", VERSION);
        node.put("run", cursor.runId());
        node.put("d", cursor.departmentIndex());
        if (cursor.pageToken() != null) {
            node.put("t", cursor.pageToken());
        }
        byte[] payload = jsonMapper.writeValueAsString(node).getBytes(StandardCharsets.UTF_8);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(payload);
    }

    public FeishuSyncCursor decode(String value) {
        JsonNode node = read(value);
        int version = requiredInt(node, "v");
        if (version != VERSION) {
            throw new FeishuCursorException(
                    "feishu directory cursor version " + version + " is not supported");
        }
        return new FeishuSyncCursor(
                requiredText(node, "run"),
                requiredInt(node, "d"),
                optionalText(node, "t"));
    }

    private JsonNode read(String value) {
        byte[] payload;
        try {
            payload = Base64.getUrlDecoder().decode(value);
        } catch (IllegalArgumentException e) {
            throw new FeishuCursorException("feishu directory cursor is not valid base64url", e);
        }
        try {
            return jsonMapper.readTree(payload);
        } catch (JacksonException e) {
            throw new FeishuCursorException("feishu directory cursor is not valid JSON", e);
        }
    }

    private static int requiredInt(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            throw new FeishuCursorException("feishu directory cursor is missing " + field);
        }
        if (!value.isIntegralNumber()) {
            throw new FeishuCursorException(
                    "feishu directory cursor field " + field + " is not an integer");
        }
        long result = value.longValue();
        if (result < 0 || result > Integer.MAX_VALUE) {
            throw new FeishuCursorException(
                    "feishu directory cursor field " + field + " is out of range");
        }
        return (int) result;
    }

    private static String requiredText(JsonNode node, String field) {
        String text = optionalText(node, field);
        if (text == null) {
            throw new FeishuCursorException(
                    "feishu directory cursor field " + field + " must be non-blank text");
        }
        return text;
    }

    private static String optionalText(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        if (!value.isString() || value.stringValue().isBlank()) {
            throw new FeishuCursorException(
                    "feishu directory cursor field " + field + " must be non-blank text");
        }
        return value.stringValue();
    }
}