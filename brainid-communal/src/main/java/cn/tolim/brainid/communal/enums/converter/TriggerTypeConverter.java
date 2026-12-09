package cn.tolim.brainid.communal.enums.converter;

import cn.tolim.brainid.communal.enums.TriggerType;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Objects;

@Converter(autoApply = true)
public class TriggerTypeConverter implements AttributeConverter<TriggerType, String> {

  @Override
  public String convertToDatabaseColumn(TriggerType attribute) {
    if (!Objects.isNull(attribute)) {
      return attribute.getCode();
    }
    return null;
  }

  @Override
  public TriggerType convertToEntityAttribute(String dbData) {
    return TriggerType.getType(dbData);
  }
}
