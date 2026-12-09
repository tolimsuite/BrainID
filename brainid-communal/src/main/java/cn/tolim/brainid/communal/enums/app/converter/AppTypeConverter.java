package cn.tolim.brainid.communal.enums.app.converter;

import cn.tolim.brainid.communal.enums.app.AppType;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Objects;

@Converter(autoApply = true)
public class AppTypeConverter implements AttributeConverter<AppType, String> {

  @Override
  public String convertToDatabaseColumn(AppType attribute) {
    if (Objects.isNull(attribute)) {
      return null;
    }
    return attribute.getCode();
  }

  @Override
  public AppType convertToEntityAttribute(String dbData) {
    return AppType.getType(dbData);
  }
}
