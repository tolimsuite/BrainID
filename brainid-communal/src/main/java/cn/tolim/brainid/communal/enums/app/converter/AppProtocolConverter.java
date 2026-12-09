package cn.tolim.brainid.communal.enums.app.converter;

import cn.tolim.brainid.communal.enums.app.AppProtocol;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Objects;

@Converter(autoApply = true)
public class AppProtocolConverter implements AttributeConverter<AppProtocol, String> {

  @Override
  public String convertToDatabaseColumn(AppProtocol attribute) {
    if (Objects.isNull(attribute)) {
      return null;
    }
    return attribute.getCode();
  }

  @Override
  public AppProtocol convertToEntityAttribute(String dbData) {
    return AppProtocol.getType(dbData);
  }
}
