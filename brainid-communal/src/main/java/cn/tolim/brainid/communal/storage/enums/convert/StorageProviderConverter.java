package cn.tolim.brainid.communal.storage.enums.convert;

import cn.tolim.brainid.communal.storage.enums.StorageProvider;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Objects;

@Converter(autoApply = true)
public class StorageProviderConverter implements AttributeConverter<StorageProvider, String> {

  @Override
  public String convertToDatabaseColumn(StorageProvider attribute) {
    if (Objects.isNull(attribute)) {
      return null;
    }
    return attribute.getCode();
  }

  @Override
  public StorageProvider convertToEntityAttribute(String dbData) {
    return StorageProvider.getType(dbData);
  }
}
