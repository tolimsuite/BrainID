package cn.tolim.brainid.communal.enums.converter;

import cn.tolim.brainid.communal.enums.MailType;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Objects;

@Converter(autoApply = true)
public class MailTypeConverter implements AttributeConverter<MailType, String> {

  @Override
  public String convertToDatabaseColumn(MailType attribute) {
    if (!Objects.isNull(attribute)) {
      return attribute.getCode();
    }
    return null;
  }

  @Override
  public MailType convertToEntityAttribute(String dbData) {
    return MailType.getType(dbData);
  }
}
