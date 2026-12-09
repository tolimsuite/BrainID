package cn.tolim.brainid.communal.enums.identitysource.converter;

import cn.tolim.brainid.communal.enums.identitysource.IdentitySourceActionType;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Objects;

@Converter(autoApply = true)
public class IdentitySourceActionTypeConverter
    implements AttributeConverter<IdentitySourceActionType, String> {

  @Override
  public String convertToDatabaseColumn(IdentitySourceActionType attribute) {
    if (!Objects.isNull(attribute)) {
      return attribute.getCode();
    }
    return null;
  }

  @Override
  public IdentitySourceActionType convertToEntityAttribute(String dbData) {
    return IdentitySourceActionType.getType(dbData);
  }
}
