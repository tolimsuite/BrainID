package cn.tolim.brainid.communal.enums.app.converter;

import cn.tolim.brainid.communal.enums.app.AppGroupType;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Objects;

@Converter(autoApply = true)
public class AppGroupTypeConverter implements AttributeConverter<AppGroupType, String> {

  @Override
  public String convertToDatabaseColumn(AppGroupType attribute) {
    if (!Objects.isNull(attribute)) {
      return attribute.getCode();
    }
    return null;
  }

  @Override
  public AppGroupType convertToEntityAttribute(String dbData) {
    return AppGroupType.getType(dbData);
  }
}
