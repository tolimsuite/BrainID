package cn.tolim.brainid.mgpt.sync;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

public record ChangeNotification(String table, String op, String id, String instId) {

    public static ChangeNotification parse(ObjectMapper objectMapper, String payload) {
        JsonNode node;
        try {
            node = objectMapper.readTree(payload);
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException(
                    "Change notification payload is not valid JSON: " + payload, exception);
        }
        return new ChangeNotification(
                requireText(node, payload, "table"),
                requireText(node, payload, "op"),
                requireText(node, payload, "id"),
                requireText(node, payload, "instid"));
    }

    public String key() {
        return table + ':' + id;
    }

    private static String requireText(JsonNode node, String payload, String field) {
        JsonNode value = node.path(field);
        if (!value.isTextual() || value.asText().isBlank()) {
            throw new IllegalArgumentException("Change notification payload has no " + field
                    + " value: " + payload);
        }
        return value.asText();
    }
}