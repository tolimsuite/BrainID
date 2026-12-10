package cn.tolim.brainid.communal.entity.account.converter;

import cn.tolim.brainid.support.security.userdetails.UserType;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Objects;

@Converter
public class UserTypeConverter implements AttributeConverter<UserType, String> {

  @Override
  public String convertToDatabaseColumn(UserType attribute) {
    if (Objects.isNull(attribute)) {
      return null;
    }
    return attribute.getType();
  }

  @Override
  public UserType convertToEntityAttribute(String dbData) {
    return UserType.getUserType(dbData);
  }
}
