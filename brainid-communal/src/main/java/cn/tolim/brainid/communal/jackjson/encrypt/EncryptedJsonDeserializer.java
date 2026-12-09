package cn.tolim.brainid.communal.jackjson.encrypt;

import org.apache.commons.lang3.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;

public class EncryptedJsonDeserializer extends ValueDeserializer<Object> {

  private final JsonEncryptType deserializerJsonEncryptType;

  public EncryptedJsonDeserializer(JsonEncryptType deserializerJsonEncryptType) {
    this.deserializerJsonEncryptType = deserializerJsonEncryptType;
  }

  @Override
  public Object deserialize(JsonParser parser, DeserializationContext context)
      throws JacksonException {
    String value = parser.getValueAsString();
    if (StringUtils.isBlank(value)) {
      return null;
    }
    if (JsonEncryptType.ENCRYPT == deserializerJsonEncryptType) {
      return EncryptContextHelp.encrypt(value);
    }
    if (JsonEncryptType.DECRYPT == deserializerJsonEncryptType) {
      return EncryptContextHelp.decrypt(value);
    }
    return value;
  }
}
