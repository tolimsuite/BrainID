package cn.tolim.brainid.communal.enums.app;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;

public enum SamlNameIdValueType implements BaseEnum {
  USERNAME("username", "Username"),

  EMAIL("email", "Email"),

  USER_ID("user_id", "User ID");

  @JsonValue private final String code;

  private final String desc;

  SamlNameIdValueType(String code, String desc) {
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
  public static SamlNameIdValueType getType(String code) {
    for (SamlNameIdValueType value : values()) {
      if (value.getCode().equals(code)) {
        return value;
      }
    }
    return null;
  }
}
