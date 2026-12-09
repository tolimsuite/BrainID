package cn.tolim.brainid.communal.enums.account.converter;

import cn.tolim.brainid.communal.enums.account.UserIdType;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Objects;

@Converter(autoApply = true)
public class UserIdTypeConverter implements AttributeConverter<UserIdType, String> {

  @Override
  public String convertToDatabaseColumn(UserIdType attribute) {
    if (!Objects.isNull(attribute)) {
      return attribute.getCode();
    }
    return null;
  }

  @Override
  public UserIdType convertToEntityAttribute(String dbData) {
    return UserIdType.getType(dbData);
  }
}
