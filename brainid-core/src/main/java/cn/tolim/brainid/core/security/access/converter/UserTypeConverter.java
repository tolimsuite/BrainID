package cn.tolim.brainid.core.security.access.converter;

import static cn.tolim.brainid.support.security.userdetails.UserType.*;

import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.userdetails.UserType;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Objects;

@Converter(autoApply = true)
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
    if (ADMIN.getType().equals(dbData)) {
      return ADMIN;
    }
    if (USER.getType().equals(dbData)) {
      return USER;
    }
    throw new BrainIdException(Messages.get("error.core.user.type_unknown"));
  }
}
