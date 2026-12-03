package cn.tolim.brainid.communal.authentication.social.oauth.util;

import cn.tolim.brainid.communal.authentication.social.oauth.exception.AuthHttpException;
import tools.jackson.core.JacksonException;
import tools.jackson.core.json.JsonReadFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

public final class OAuthJsonCodec {

    private static final ObjectMapper OBJECT_MAPPER = JsonMapper.builder()
            .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
            .enable(JsonReadFeature.ALLOW_SINGLE_QUOTES)
            .enable(JsonReadFeature.ALLOW_UNESCAPED_CONTROL_CHARS)
            .build();

    private OAuthJsonCodec() {
    }

    public static ObjectMapper getObjectMapper() {
        return OBJECT_MAPPER;
    }

    public static String toJson(Object value) {
        try {
            return OBJECT_MAPPER.writeValueAsString(value);
        } catch (JacksonException e) {
            throw new AuthHttpException("Failed to serialize JSON payload", e);
        }
    }

    public static JsonNode toNode(String content) {
        if (content == null || content.isBlank()) {
            throw new AuthHttpException("JSON response body is empty");
        }
        try {
            return OBJECT_MAPPER.readTree(content);
        } catch (JacksonException e) {
            throw new AuthHttpException("Failed to parse JSON response", e);
        }
    }
}
