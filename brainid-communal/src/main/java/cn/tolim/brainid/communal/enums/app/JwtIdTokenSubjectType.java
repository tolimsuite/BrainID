package cn.tolim.brainid.communal.enums.app;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;

public enum JwtIdTokenSubjectType implements BaseEnum {
  USER_ID("user_id"),

  APP_USER("app_user");

  @JsonValue private final String code;

  JwtIdTokenSubjectType(String code) {
    this.code = code;
  }

  @Override
  public String getCode() {
    return code;
  }

  @Override
  public String getDesc() {
    return null;
  }

  @EnumConvert
  public static JwtIdTokenSubjectType getType(String code) {
    JwtIdTokenSubjectType[] values = values();
    for (JwtIdTokenSubjectType status : values) {
      if (String.valueOf(status.getCode()).equals(code)) {
        return status;
      }
    }
    return null;
  }

  @Override
  public String toString() {
    return this.code;
  }
}
