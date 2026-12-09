package cn.tolim.brainid.communal.enums.app;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;

public enum AppPolicyObjectType implements BaseEnum {
  ROLE("ROLE", "Role"),

  PERMISSION("PERMISSION", "Permission"),

  RESOURCE("RESOURCE", "Resource");

  @JsonValue private final String code;

  private final String desc;

  AppPolicyObjectType(String code, String desc) {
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
  public static AppPolicyObjectType getType(String code) {
    AppPolicyObjectType[] values = values();
    for (AppPolicyObjectType status : values) {
      if (String.valueOf(status.getCode()).equals(code)) {
        return status;
      }
    }
    return null;
  }
}
