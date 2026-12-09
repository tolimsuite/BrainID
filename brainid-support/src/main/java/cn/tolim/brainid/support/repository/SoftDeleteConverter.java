package cn.tolim.brainid.support.repository;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter
public class SoftDeleteConverter implements AttributeConverter<Boolean, Boolean> {

  @Override
  public Boolean convertToDatabaseColumn(Boolean deleted) {
    return Boolean.TRUE.equals(deleted);
  }

  @Override
  public Boolean convertToEntityAttribute(Boolean stored) {
    return Boolean.TRUE.equals(stored);
  }
}
