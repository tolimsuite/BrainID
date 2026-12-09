package cn.tolim.brainid.communal.enums.app;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;

public enum AppPolicyEffect implements BaseEnum {
  Allow("ALLOW", "Allow"),

  Deny("DENY", "Deny");

  @JsonValue private final String code;

  private final String desc;

  AppPolicyEffect(String code, String desc) {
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
  public static AppPolicyEffect getType(String code) {
    AppPolicyEffect[] values = values();
    for (AppPolicyEffect status : values) {
      if (String.valueOf(status.getCode()).equals(code)) {
        return status;
      }
    }
    return null;
  }
}
