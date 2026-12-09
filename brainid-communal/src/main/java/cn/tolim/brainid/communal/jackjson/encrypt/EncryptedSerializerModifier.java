package cn.tolim.brainid.communal.jackjson.encrypt;

import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.BeanDescription;
import tools.jackson.databind.SerializationConfig;
import tools.jackson.databind.ValueSerializer;
import tools.jackson.databind.ser.BeanPropertyWriter;
import tools.jackson.databind.ser.ValueSerializerModifier;

public class EncryptedSerializerModifier extends ValueSerializerModifier {

  private final JsonEncryptType jsonEncryptType;

  public EncryptedSerializerModifier() {
    this.jsonEncryptType = null;
  }

  public EncryptedSerializerModifier(JsonEncryptType jsonEncryptType) {
    this.jsonEncryptType = jsonEncryptType;
  }

  @Override
  public List<BeanPropertyWriter> changeProperties(
      SerializationConfig config,
      BeanDescription.Supplier beanDescription,
      List<BeanPropertyWriter> beanProperties) {
    List<BeanPropertyWriter> writers = new ArrayList<>();
    for (BeanPropertyWriter writer : beanProperties) {
      JsonPropertyEncrypt annotation = writer.getAnnotation(JsonPropertyEncrypt.class);
      if (annotation == null) {
        writers.add(writer);
        continue;
      }
      JsonEncryptType type = jsonEncryptType == null ? annotation.serializer() : jsonEncryptType;
      ValueSerializer<Object> serializer =
          new EncryptedJsonSerializer(writer.getSerializer(), type);
      writer.assignSerializer(serializer);
      writers.add(writer);
    }
    return writers;
  }
}
