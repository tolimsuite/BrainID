package cn.tolim.brainid.communal.enums.account;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;

public enum UserIdType implements BaseEnum {
  IDENTITY_CARD("identity_card", "National ID");

  @JsonValue private final String code;

  private final String desc;

  UserIdType(String code, String desc) {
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
  public static UserIdType getType(String code) {
    UserIdType[] values = values();
    for (UserIdType source : values) {
      if (String.valueOf(source.getCode()).equals(code)) {
        return source;
      }
    }
    return null;
  }

  public static UserIdType getName(String name) {
    UserIdType[] values = values();
    for (UserIdType source : values) {
      if (source.name().equals(name)) {
        return source;
      }
    }
    return null;
  }

  @Override
  public String toString() {
    return this.code;
  }
}
