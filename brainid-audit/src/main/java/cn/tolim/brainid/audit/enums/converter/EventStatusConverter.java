package cn.tolim.brainid.audit.enums.converter;

import cn.tolim.brainid.audit.enums.EventStatus;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Objects;

@Converter(autoApply = true)
public class EventStatusConverter implements AttributeConverter<EventStatus, String> {

  @Override
  public String convertToDatabaseColumn(EventStatus attribute) {
    if (Objects.isNull(attribute)) {
      return null;
    }
    return attribute.getCode();
  }

  @Override
  public EventStatus convertToEntityAttribute(String dbData) {
    return EventStatus.getType(dbData);
  }
}
