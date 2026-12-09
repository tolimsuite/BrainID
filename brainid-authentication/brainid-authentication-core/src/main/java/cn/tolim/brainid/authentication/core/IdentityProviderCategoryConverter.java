package cn.tolim.brainid.authentication.core;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Objects;

@Converter(autoApply = true)
public class IdentityProviderCategoryConverter
    implements AttributeConverter<IdentityProviderCategory, String> {

  @Override
  public String convertToDatabaseColumn(IdentityProviderCategory attribute) {
    if (!Objects.isNull(attribute)) {
      return attribute.getCode();
    }
    return null;
  }

  @Override
  public IdentityProviderCategory convertToEntityAttribute(String dbData) {
    return IdentityProviderCategory.getType(dbData);
  }
}
