package cn.tolim.brainid.communal.enums.app.converter;

import cn.tolim.brainid.communal.enums.app.AppPolicyEffect;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Objects;

@Converter(autoApply = true)
public class AppPolicyEffectConverter implements AttributeConverter<AppPolicyEffect, String> {

  @Override
  public String convertToDatabaseColumn(AppPolicyEffect attribute) {
    if (!Objects.isNull(attribute)) {
      return attribute.getCode();
    }
    return null;
  }

  @Override
  public AppPolicyEffect convertToEntityAttribute(String dbData) {
    return AppPolicyEffect.getType(dbData);
  }
}
