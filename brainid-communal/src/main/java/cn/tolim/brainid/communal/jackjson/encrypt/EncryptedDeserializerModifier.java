package cn.tolim.brainid.communal.jackjson.encrypt;

import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.BeanDescription;
import tools.jackson.databind.DeserializationConfig;
import tools.jackson.databind.deser.BeanDeserializerBuilder;
import tools.jackson.databind.deser.SettableBeanProperty;
import tools.jackson.databind.deser.ValueDeserializerModifier;

public class EncryptedDeserializerModifier extends ValueDeserializerModifier {

  private final JsonEncryptType jsonEncryptType;

  public EncryptedDeserializerModifier() {
    this.jsonEncryptType = null;
  }

  public EncryptedDeserializerModifier(JsonEncryptType jsonEncryptType) {
    this.jsonEncryptType = jsonEncryptType;
  }

  @Override
  public BeanDeserializerBuilder updateBuilder(
      DeserializationConfig config,
      BeanDescription.Supplier beanDescription,
      BeanDeserializerBuilder builder) {
    var iterator = builder.getProperties();
    List<SettableBeanProperty> properties = new ArrayList<>();
    iterator.forEachRemaining(properties::add);
    for (SettableBeanProperty property : properties) {
      JsonPropertyEncrypt annotation = property.getAnnotation(JsonPropertyEncrypt.class);
      if (annotation != null) {
        JsonEncryptType type =
            jsonEncryptType == null ? annotation.deserializer() : jsonEncryptType;
        builder.addOrReplaceProperty(
            property.withValueDeserializer(new EncryptedJsonDeserializer(type)), true);
      }
    }
    return builder;
  }
}
