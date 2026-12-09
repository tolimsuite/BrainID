package cn.tolim.brainid.communal.enums.app;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;

public enum AppGroupType implements BaseEnum {
  DEFAULT("default", "Default group"),

  CUSTOM("custom", "Custom group");

  @JsonValue private final String code;
  private final String desc;

  AppGroupType(String code, String desc) {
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
  public static AppGroupType getType(String code) {
    AppGroupType[] values = values();
    for (AppGroupType status : values) {
      if (String.valueOf(status.getCode()).equals(code)) {
        return status;
      }
    }
    return null;
  }
}
