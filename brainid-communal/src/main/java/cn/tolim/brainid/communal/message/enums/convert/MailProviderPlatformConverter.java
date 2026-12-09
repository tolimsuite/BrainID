package cn.tolim.brainid.communal.message.enums.convert;

import cn.tolim.brainid.communal.message.enums.MailProvider;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Objects;

@Converter(autoApply = true)
public class MailProviderPlatformConverter implements AttributeConverter<MailProvider, String> {

  @Override
  public String convertToDatabaseColumn(MailProvider attribute) {
    if (Objects.isNull(attribute)) {
      return null;
    }
    return attribute.getCode();
  }

  @Override
  public MailProvider convertToEntityAttribute(String dbData) {
    return MailProvider.getType(dbData);
  }
}
