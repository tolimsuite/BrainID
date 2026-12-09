package cn.tolim.brainid.communal.message.enums.convert;

import cn.tolim.brainid.communal.message.enums.MessageType;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Objects;

@Converter(autoApply = true)
public class MessageTypeConverter implements AttributeConverter<MessageType, String> {

  @Override
  public String convertToDatabaseColumn(MessageType attribute) {
    if (Objects.isNull(attribute)) {
      return null;
    }
    return attribute.getCode();
  }

  @Override
  public MessageType convertToEntityAttribute(String dbData) {
    return MessageType.getType(dbData);
  }
}
