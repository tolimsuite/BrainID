package cn.tolim.brainid.communal.enums.app;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;

public enum AppPolicySubjectType implements BaseEnum {
  ROLE("ROLE", "Role"),

  USER("USER", "User"),

  ORGANIZATION("ORGANIZATION", "Organization"),

  USER_GROUP("USER_GROUP", "Group"),

  CLIENT("CLIENT", "Client");

  @JsonValue private final String code;

  private final String desc;

  AppPolicySubjectType(String code, String desc) {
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
  public static AppPolicySubjectType getType(String code) {
    AppPolicySubjectType[] values = values();
    for (AppPolicySubjectType status : values) {
      if (String.valueOf(status.getCode()).equals(code)) {
        return status;
      }
    }
    return null;
  }
}
