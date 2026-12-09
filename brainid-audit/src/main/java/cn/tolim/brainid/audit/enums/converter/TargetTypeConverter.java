package cn.tolim.brainid.audit.enums.converter;

import cn.tolim.brainid.audit.enums.TargetType;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Objects;

@Converter(autoApply = true)
public class TargetTypeConverter implements AttributeConverter<TargetType, String> {

  @Override
  public String convertToDatabaseColumn(TargetType attribute) {
    if (Objects.isNull(attribute)) {
      return null;
    }
    return attribute.getCode();
  }

  @Override
  public TargetType convertToEntityAttribute(String dbData) {
    return TargetType.getType(dbData);
  }
}
