package cn.tolim.brainid.communal.enums.app.converter;

import cn.tolim.brainid.communal.enums.app.FormSubmitType;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Objects;

@Converter(autoApply = true)
public class FormSubmitTypeConverter implements AttributeConverter<FormSubmitType, String> {

  @Override
  public String convertToDatabaseColumn(FormSubmitType attribute) {
    if (Objects.isNull(attribute)) {
      return null;
    }
    return attribute.getCode();
  }

  @Override
  public FormSubmitType convertToEntityAttribute(String dbData) {
    return FormSubmitType.getType(dbData);
  }
}
