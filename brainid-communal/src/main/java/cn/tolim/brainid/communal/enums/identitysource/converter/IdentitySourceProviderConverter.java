package cn.tolim.brainid.communal.enums.identitysource.converter;

import cn.tolim.brainid.communal.enums.identitysource.IdentitySourceProvider;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Objects;

@Converter(autoApply = true)
public class IdentitySourceProviderConverter
    implements AttributeConverter<IdentitySourceProvider, String> {

  @Override
  public String convertToDatabaseColumn(IdentitySourceProvider attribute) {
    if (!Objects.isNull(attribute)) {
      return attribute.getCode();
    }
    return null;
  }

  @Override
  public IdentitySourceProvider convertToEntityAttribute(String dbData) {
    return IdentitySourceProvider.getType(dbData);
  }
}
