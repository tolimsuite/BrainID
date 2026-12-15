package cn.tolim.brainid.communal.enums;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;

public enum UserStatus implements BaseEnum {
  ENABLED("enabled"),

  DISABLED("disabled"),

  LOCKED("locked"),

  EXPIRED_LOCKED("expired_locked"),

  PASSWORD_EXPIRED_LOCKED("password_expired_locked");

  @JsonValue private final String code;

  UserStatus(String code) {
    this.code = code;
  }

  @Override
  public String getCode() {
    return code;
  }

  @Override
  public String getDesc() {
    return Messages.get("display.user_status." + code);
  }

  @EnumConvert
  public static UserStatus getStatus(String code) {
    UserStatus[] values = values();
    for (UserStatus status : values) {
      if (String.valueOf(status.getCode()).equals(code)) {
        return status;
      }
    }
    return null;
  }

  @Override
  public String toString() {
    return code;
  }
}
