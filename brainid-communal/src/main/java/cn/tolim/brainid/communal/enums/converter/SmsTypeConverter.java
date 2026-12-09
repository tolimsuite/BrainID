package cn.tolim.brainid.communal.enums.converter;

import cn.tolim.brainid.communal.enums.SmsType;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Objects;

@Converter(autoApply = true)
public class SmsTypeConverter implements AttributeConverter<SmsType, String> {

  @Override
  public String convertToDatabaseColumn(SmsType attribute) {
    if (!Objects.isNull(attribute)) {
      return attribute.getCode();
    }
    return null;
  }

  @Override
  public SmsType convertToEntityAttribute(String dbData) {
    return SmsType.getType(dbData);
  }
}
