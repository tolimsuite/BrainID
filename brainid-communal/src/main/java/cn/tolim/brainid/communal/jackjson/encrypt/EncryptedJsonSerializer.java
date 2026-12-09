package cn.tolim.brainid.communal.jackjson.encrypt;

import java.io.StringWriter;
import org.apache.commons.lang3.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;

public class EncryptedJsonSerializer extends ValueSerializer<Object> {

  private final ValueSerializer<Object> serializer;
  private final JsonEncryptType serializerJsonEncryptType;

  public EncryptedJsonSerializer() {
    this.serializer = null;
    this.serializerJsonEncryptType = null;
  }

  public EncryptedJsonSerializer(
      ValueSerializer<Object> serializer, JsonEncryptType serializerJsonEncryptType) {
    this.serializer = serializer;
    this.serializerJsonEncryptType = serializerJsonEncryptType;
  }

  @Override
  public void serialize(Object value, JsonGenerator generator, SerializationContext context)
      throws JacksonException {
    if (value == null || StringUtils.isEmpty(String.valueOf(value))) {
      writeValue(value, generator, context);
      return;
    }
    String plain =
        value instanceof CharSequence sequence
            ? sequence.toString()
            : serializeValue(value, generator, context);
    String newValue = transform(plain);
    generator.writeString(newValue);
  }

  private String serializeValue(Object value, JsonGenerator generator, SerializationContext context)
      throws JacksonException {
    StringWriter writer = new StringWriter();
    JsonGenerator nested = generator.objectWriteContext().createGenerator(writer);
    writeValue(value, nested, context);
    nested.close();
    String serialized = writer.getBuffer().toString();
    return serialized.length() >= 2 && serialized.startsWith("\"") && serialized.endsWith("\"")
        ? serialized.substring(1, serialized.length() - 1)
        : serialized;
  }

  private String transform(String value) {
    if (JsonEncryptType.ENCRYPT == serializerJsonEncryptType) {
      return EncryptContextHelp.encrypt(value);
    }
    if (JsonEncryptType.DECRYPT == serializerJsonEncryptType) {
      return EncryptContextHelp.decrypt(value);
    }
    return value;
  }

  private void writeValue(Object value, JsonGenerator generator, SerializationContext context)
      throws JacksonException {
    if (serializer == null) {
      context.writeValue(generator, value);
    } else {
      serializer.serialize(value, generator, context);
    }
  }
}
