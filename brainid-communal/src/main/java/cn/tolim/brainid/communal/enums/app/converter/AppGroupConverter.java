package cn.tolim.brainid.communal.enums.app.converter;

import cn.tolim.brainid.communal.enums.app.AppDefaultGroup;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Objects;

@Converter(autoApply = true)
public class AppGroupConverter implements AttributeConverter<AppDefaultGroup, String> {

  @Override
  public String convertToDatabaseColumn(AppDefaultGroup attribute) {
    if (Objects.isNull(attribute)) {
      return null;
    }
    return attribute.getCode();
  }

  @Override
  public AppDefaultGroup convertToEntityAttribute(String dbData) {
    return AppDefaultGroup.getType(dbData);
  }
}
