package cn.tolim.brainid.communal.enums.app;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;

public enum AppType implements BaseEnum {
  STANDARD("standard", "Standard application");

  @JsonValue private final String code;

  private final String desc;

  AppType(String code, String desc) {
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
  public static AppType getType(String code) {
    AppType[] values = values();
    for (AppType source : values) {
      if (String.valueOf(source.getCode()).equals(code)) {
        return source;
      }
    }
    return null;
  }

  public static AppType getName(String name) {
    AppType[] values = values();
    for (AppType source : values) {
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
