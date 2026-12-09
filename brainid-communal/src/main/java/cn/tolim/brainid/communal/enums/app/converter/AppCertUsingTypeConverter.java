package cn.tolim.brainid.communal.enums.app.converter;

import cn.tolim.brainid.communal.enums.app.AppCertUsingType;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Objects;

@Converter(autoApply = true)
public class AppCertUsingTypeConverter implements AttributeConverter<AppCertUsingType, String> {

  @Override
  public String convertToDatabaseColumn(AppCertUsingType attribute) {
    if (Objects.isNull(attribute)) {
      return null;
    }
    return attribute.getCode();
  }

  @Override
  public AppCertUsingType convertToEntityAttribute(String dbData) {
    return AppCertUsingType.getType(dbData);
  }
}
