package cn.tolim.brainid.communal.enums.app.converter;

import cn.tolim.brainid.communal.enums.app.AppPolicySubjectType;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Objects;

@Converter(autoApply = true)
public class AppPolicySubjectConverter implements AttributeConverter<AppPolicySubjectType, String> {

  @Override
  public String convertToDatabaseColumn(AppPolicySubjectType attribute) {
    if (!Objects.isNull(attribute)) {
      return attribute.getCode();
    }
    return null;
  }

  @Override
  public AppPolicySubjectType convertToEntityAttribute(String dbData) {
    return AppPolicySubjectType.getType(dbData);
  }
}
