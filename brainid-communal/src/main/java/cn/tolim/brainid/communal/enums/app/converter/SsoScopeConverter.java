package cn.tolim.brainid.communal.enums.app.converter;

import cn.tolim.brainid.communal.enums.app.AuthorizationType;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Objects;

@Converter(autoApply = true)
public class SsoScopeConverter implements AttributeConverter<AuthorizationType, String> {

  @Override
  public String convertToDatabaseColumn(AuthorizationType attribute) {
    if (!Objects.isNull(attribute)) {
      return attribute.getCode();
    }
    return null;
  }

  @Override
  public AuthorizationType convertToEntityAttribute(String dbData) {
    return AuthorizationType.getType(dbData);
  }
}
