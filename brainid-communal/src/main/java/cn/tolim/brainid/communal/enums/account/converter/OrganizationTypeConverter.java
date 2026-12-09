package cn.tolim.brainid.communal.enums.account.converter;

import cn.tolim.brainid.communal.enums.account.OrganizationType;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Objects;

@Converter(autoApply = true)
public class OrganizationTypeConverter implements AttributeConverter<OrganizationType, String> {

  @Override
  public String convertToDatabaseColumn(OrganizationType attribute) {
    if (!Objects.isNull(attribute)) {
      return attribute.getCode();
    }
    return null;
  }

  @Override
  public OrganizationType convertToEntityAttribute(String dbData) {
    return OrganizationType.getType(dbData);
  }
}
