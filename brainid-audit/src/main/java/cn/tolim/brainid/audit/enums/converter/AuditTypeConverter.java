package cn.tolim.brainid.audit.enums.converter;

import cn.tolim.brainid.audit.event.type.EventType;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Objects;

@Converter(autoApply = true)
public class AuditTypeConverter implements AttributeConverter<EventType, String> {

  @Override
  public String convertToDatabaseColumn(EventType attribute) {
    if (Objects.isNull(attribute)) {
      return null;
    }
    return attribute.getCode();
  }

  @Override
  public EventType convertToEntityAttribute(String dbData) {
    return EventType.getType(dbData);
  }
}
