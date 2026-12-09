package cn.tolim.brainid.communal.message.enums.convert;

import cn.tolim.brainid.communal.message.enums.SmsProvider;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Objects;

@Converter(autoApply = true)
public class SmsProviderConverter implements AttributeConverter<SmsProvider, String> {

  @Override
  public String convertToDatabaseColumn(SmsProvider attribute) {
    if (Objects.isNull(attribute)) {
      return null;
    }
    return attribute.getCode();
  }

  @Override
  public SmsProvider convertToEntityAttribute(String dbData) {
    return SmsProvider.getType(dbData);
  }
}
