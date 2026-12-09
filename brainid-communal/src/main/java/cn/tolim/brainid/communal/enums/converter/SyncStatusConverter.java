package cn.tolim.brainid.communal.enums.converter;

import cn.tolim.brainid.communal.enums.SyncStatus;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Objects;

@Converter(autoApply = true)
public class SyncStatusConverter implements AttributeConverter<SyncStatus, String> {

  @Override
  public String convertToDatabaseColumn(SyncStatus attribute) {
    if (!Objects.isNull(attribute)) {
      return attribute.getCode();
    }
    return null;
  }

  @Override
  public SyncStatus convertToEntityAttribute(String dbData) {
    return SyncStatus.getStatus(dbData);
  }
}
