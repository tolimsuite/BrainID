package cn.tolim.brainid.communal.message.enums.convert;

import cn.tolim.brainid.communal.message.enums.MailSafetyType;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Objects;

@Converter(autoApply = true)
public class MailSafetyTypeConverter implements AttributeConverter<MailSafetyType, String> {

  @Override
  public String convertToDatabaseColumn(MailSafetyType attribute) {
    if (Objects.isNull(attribute)) {
      return null;
    }
    return attribute.getCode();
  }

  @Override
  public MailSafetyType convertToEntityAttribute(String dbData) {
    return MailSafetyType.getType(dbData);
  }
}
