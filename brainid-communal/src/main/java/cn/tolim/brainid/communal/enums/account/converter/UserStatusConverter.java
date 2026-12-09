package cn.tolim.brainid.communal.enums.account.converter;

import cn.tolim.brainid.communal.enums.UserStatus;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Objects;

@Converter(autoApply = true)
public class UserStatusConverter implements AttributeConverter<UserStatus, String> {

  @Override
  public String convertToDatabaseColumn(UserStatus attribute) {
    if (!Objects.isNull(attribute)) {
      return attribute.getCode();
    }
    return null;
  }

  @Override
  public UserStatus convertToEntityAttribute(String dbData) {
    return UserStatus.getStatus(dbData);
  }
}
