package cn.tolim.brainid.communal.enums.identitysource.converter;

import cn.tolim.brainid.communal.enums.identitysource.IdentitySourceObjectType;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Objects;

@Converter(autoApply = true)
public class IdentitySourceObjectTypeConverter
    implements AttributeConverter<IdentitySourceObjectType, String> {

  @Override
  public String convertToDatabaseColumn(IdentitySourceObjectType attribute) {
    if (!Objects.isNull(attribute)) {
      return attribute.getCode();
    }
    return null;
  }

  @Override
  public IdentitySourceObjectType convertToEntityAttribute(String dbData) {
    return IdentitySourceObjectType.getType(dbData);
  }
}
