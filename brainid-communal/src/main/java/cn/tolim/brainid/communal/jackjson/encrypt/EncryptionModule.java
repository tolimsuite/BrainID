package cn.tolim.brainid.communal.jackjson.encrypt;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import tools.jackson.databind.DefaultTyping;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JacksonModule;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;
import tools.jackson.databind.module.SimpleModule;

public class EncryptionModule extends SimpleModule {

  private final JsonEncryptType serializer;
  private final JsonEncryptType deserializer;

  public EncryptionModule() {
    this.serializer = null;
    this.deserializer = null;
  }

  public EncryptionModule(JsonEncryptType serializer, JsonEncryptType deserializer) {
    this.serializer = serializer;
    this.deserializer = deserializer;
  }

  @Override
  public void setupModule(JacksonModule.SetupContext context) {
    context.addSerializerModifier(new EncryptedSerializerModifier(serializer));
    context.addDeserializerModifier(new EncryptedDeserializerModifier(deserializer));
  }

  public static ObjectMapper serializerEncrypt() {
    return createMapper(JsonEncryptType.ENCRYPT, JsonEncryptType.NONE);
  }

  public static ObjectMapper deserializerEncrypt() {
    return createMapper(JsonEncryptType.NONE, JsonEncryptType.ENCRYPT);
  }

  public static ObjectMapper serializerDecrypt() {
    return createMapper(JsonEncryptType.DECRYPT, JsonEncryptType.NONE);
  }

  public static ObjectMapper deserializerDecrypt() {
    return createMapper(JsonEncryptType.NONE, JsonEncryptType.DECRYPT);
  }

  public static ObjectMapper deserializerDecryptWithDefaultTyping() {
    return mapperBuilder(JsonEncryptType.NONE, JsonEncryptType.DECRYPT)
        .activateDefaultTyping(
            defaultTypeValidator(), DefaultTyping.NON_FINAL, JsonTypeInfo.As.PROPERTY)
        .build();
  }

  public static ObjectMapper defaultTypingMapper() {
    return JsonMapper.builder()
        .activateDefaultTyping(
            defaultTypeValidator(), DefaultTyping.NON_FINAL, JsonTypeInfo.As.PROPERTY)
        .build();
  }

  public static ObjectMapper serializerEncryptWithDefaultTyping() {
    return mapperBuilder(JsonEncryptType.ENCRYPT, JsonEncryptType.NONE)
        .activateDefaultTyping(
            defaultTypeValidator(), DefaultTyping.NON_FINAL, JsonTypeInfo.As.PROPERTY)
        .build();
  }

  public static ObjectMapper plainMapper() {
    return createMapper(JsonEncryptType.NONE, JsonEncryptType.NONE);
  }

  public static ObjectMapper createMapper(
      JsonEncryptType serializer, JsonEncryptType deserializer) {
    return mapperBuilder(serializer, deserializer).build();
  }

  private static JsonMapper.Builder mapperBuilder(
      JsonEncryptType serializer, JsonEncryptType deserializer) {
    return JsonMapper.builder()
        .changeDefaultPropertyInclusion(
            inclusion -> inclusion.withValueInclusion(JsonInclude.Include.NON_NULL))
        .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
        .disable(SerializationFeature.FAIL_ON_EMPTY_BEANS)
        .addModule(new EncryptionModule(serializer, deserializer));
  }

  private static BasicPolymorphicTypeValidator defaultTypeValidator() {
    return BasicPolymorphicTypeValidator.builder().allowIfBaseType(Object.class).build();
  }
}
