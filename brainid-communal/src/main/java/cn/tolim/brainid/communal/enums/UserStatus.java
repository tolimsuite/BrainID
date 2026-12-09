package cn.tolim.brainid.communal.enums;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;

public enum UserStatus implements BaseEnum {
  ENABLED("enabled", "Enabled"),

  DISABLED("disabled", "Disabled"),

  LOCKED("locked", "Locked"),

  EXPIRED_LOCKED("expired_locked", "Expired and locked"),

  PASSWORD_EXPIRED_LOCKED("password_expired_locked", "Password expired and locked");

  @JsonValue private final String code;

  private final String desc;

  UserStatus(String code, String desc) {
    this.code = code;
    this.desc = desc;
  }

  @Override
  public String getCode() {
    return code;
  }

  @Override
  public String getDesc() {
    return desc;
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
