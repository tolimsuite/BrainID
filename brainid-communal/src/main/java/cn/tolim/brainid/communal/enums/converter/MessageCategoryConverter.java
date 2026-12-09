package cn.tolim.brainid.communal.enums.converter;

import cn.tolim.brainid.communal.enums.MessageCategory;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Objects;

@Converter(autoApply = true)
public class MessageCategoryConverter implements AttributeConverter<MessageCategory, String> {

  @Override
  public String convertToDatabaseColumn(MessageCategory attribute) {
    if (!Objects.isNull(attribute)) {
      return attribute.getCode();
    }
    return null;
  }

  @Override
  public MessageCategory convertToEntityAttribute(String dbData) {
    return MessageCategory.getType(dbData);
  }
}
