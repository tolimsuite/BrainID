package cn.tolim.brainid.communal.enums.converter;

import cn.tolim.brainid.communal.enums.Language;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Objects;

@Converter(autoApply = true)
public class LanguageConverter implements AttributeConverter<Language, String> {

  @Override
  public String convertToDatabaseColumn(Language attribute) {
    if (!Objects.isNull(attribute)) {
      return attribute.getLocale();
    }
    return null;
  }

  @Override
  public Language convertToEntityAttribute(String dbData) {
    return Language.getType(dbData);
  }
}
