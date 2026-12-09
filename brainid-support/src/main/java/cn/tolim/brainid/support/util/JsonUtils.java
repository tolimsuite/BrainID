package cn.tolim.brainid.support.util;

import java.util.Date;
import java.util.Map;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

public class JsonUtils {
  private static final JsonMapper OBJECT_MAPPER = JsonMapper.builder().build();

  public static String writeValueAsString(Object object) throws JsonUtilException {
    try {
      return OBJECT_MAPPER.writeValueAsString(object);
    } catch (JacksonException e) {
      throw new JsonUtilException(e);
    }
  }

  public static byte[] writeValueAsBytes(Object object) throws JsonUtilException {
    try {
      return OBJECT_MAPPER.writeValueAsBytes(object);
    } catch (JacksonException e) {
      throw new JsonUtilException(e);
    }
  }

  public static <T> T readValue(String s, Class<T> clazz) throws JsonUtilException {
    try {
      if (hasText(s)) {
        return OBJECT_MAPPER.readValue(s, clazz);
      } else {
        return null;
      }
    } catch (JacksonException e) {
      throw new JsonUtilException(e);
    }
  }

  public static <T> T readValue(byte[] data, Class<T> clazz) throws JsonUtilException {
    try {
      if (data != null && data.length > 0) {
        return OBJECT_MAPPER.readValue(data, clazz);
      } else {
        return null;
      }
    } catch (JacksonException e) {
      throw new JsonUtilException(e);
    }
  }

  public static <T> T readValue(String s, TypeReference<T> typeReference) {
    try {
      if (hasText(s)) {
        return OBJECT_MAPPER.readValue(s, typeReference);
      } else {
        return null;
      }
    } catch (JacksonException e) {
      throw new JsonUtilException(e);
    }
  }

  public static <T> T readValue(byte[] data, TypeReference<T> typeReference) {
    try {
      if (data != null && data.length > 0) {
        return OBJECT_MAPPER.readValue(data, typeReference);
      } else {
        return null;
      }
    } catch (JacksonException e) {
      throw new JsonUtilException(e);
    }
  }

  public static <T> T convertValue(Object object, Class<T> toClazz) throws JsonUtilException {
    try {
      if (object == null) {
        return null;
      } else {
        return OBJECT_MAPPER.convertValue(object, toClazz);
      }
    } catch (JacksonException e) {
      throw new JsonUtilException(e);
    }
  }

  public static JsonNode readTree(JsonParser p) {
    try {
      return OBJECT_MAPPER.readTree(p);
    } catch (JacksonException e) {
      throw new JsonUtilException(e);
    }
  }

  public static JsonNode readTree(String s) {
    try {
      if (hasText(s)) {
        return OBJECT_MAPPER.readTree(s);
      } else {
        return null;
      }
    } catch (JacksonException e) {
      throw new JsonUtilException(e);
    }
  }

  public static String serializeExcludingProperties(Object object, String... propertiesToExclude) {
    String serialized = JsonUtils.writeValueAsString(object);
    Map<String, Object> properties =
        JsonUtils.readValue(serialized, new TypeReference<Map<String, Object>>() {});
    for (String property : propertiesToExclude) {
      if (property.contains(".")) {
        String[] split = property.split("\\.", 2);
        if (properties.containsKey(split[0])) {
          Object inner = properties.get(split[0]);
          properties.put(
              split[0],
              JsonUtils.readValue(
                  serializeExcludingProperties(inner, split[1]),
                  new TypeReference<Map<String, Object>>() {}));
        }
      } else {
        properties.remove(property);
      }
    }
    return JsonUtils.writeValueAsString(properties);
  }

  public static String getNodeAsString(JsonNode node, String fieldName, String defaultValue) {
    JsonNode typeNode = node.get(fieldName);
    return typeNode == null ? defaultValue : typeNode.asText(defaultValue);
  }

  public static int getNodeAsInt(JsonNode node, String fieldName, int defaultValue) {
    JsonNode typeNode = node.get(fieldName);
    return typeNode == null ? defaultValue : typeNode.asInt(defaultValue);
  }

  public static boolean getNodeAsBoolean(JsonNode node, String fieldName, boolean defaultValue) {
    JsonNode typeNode = node.get(fieldName);
    return typeNode == null ? defaultValue : typeNode.asBoolean(defaultValue);
  }

  public static Date getNodeAsDate(JsonNode node, String fieldName) {
    JsonNode typeNode = node.get(fieldName);
    long date = typeNode == null ? -1 : typeNode.asLong(-1);
    if (date == -1) {
      return null;
    } else {
      return new Date(date);
    }
  }

  public static Map<String, Object> getNodeAsMap(JsonNode node) {
    return OBJECT_MAPPER.convertValue(node, Map.class);
  }

  public static boolean hasLength(CharSequence str) {
    return !(str == null || str.length() == 0);
  }

  public static boolean hasText(CharSequence str) {
    if (!hasLength(str)) {
      return false;
    }

    int strLen = str.length();
    for (int i = 0; i < strLen; i++) {
      if (!Character.isWhitespace(str.charAt(i))) {
        return true;
      }
    }
    return false;
  }

  public static class JsonUtilException extends RuntimeException {

    private static final long serialVersionUID = -4804245225960963421L;

    public JsonUtilException(Throwable cause) {
      super(cause);
    }
  }
}
