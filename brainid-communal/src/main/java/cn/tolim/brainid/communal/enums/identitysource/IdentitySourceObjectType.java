package cn.tolim.brainid.communal.enums.identitysource;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;

public enum IdentitySourceObjectType implements BaseEnum {
  USER("user", "User"),

  ORGANIZATION("organization", "Organization");

  @JsonValue private final String code;

  private final String desc;

  IdentitySourceObjectType(String code, String desc) {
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
  public static IdentitySourceObjectType getType(String code) {
    IdentitySourceObjectType[] values = values();
    for (IdentitySourceObjectType status : values) {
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
