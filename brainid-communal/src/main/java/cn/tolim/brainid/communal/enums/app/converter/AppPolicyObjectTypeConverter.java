package cn.tolim.brainid.communal.enums.app.converter;

import cn.tolim.brainid.communal.enums.app.AppPolicyObjectType;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Objects;

@Converter(autoApply = true)
public class AppPolicyObjectTypeConverter
    implements AttributeConverter<AppPolicyObjectType, String> {

  @Override
  public String convertToDatabaseColumn(AppPolicyObjectType attribute) {
    if (!Objects.isNull(attribute)) {
      return attribute.getCode();
    }
    return null;
  }

  @Override
  public AppPolicyObjectType convertToEntityAttribute(String dbData) {
    return AppPolicyObjectType.getType(dbData);
  }
}
