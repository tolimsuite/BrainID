package cn.tolim.brainid.communal.enums.app;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.web.converter.EnumConvert;

public enum AppDefaultGroup implements BaseEnum {
  DEVELOPMENT("development", "Development"),

  OPS("ops", "Operations"),

  OFFICE("office", "Office");

  private final String code;
  private final String desc;

  AppDefaultGroup(String code, String desc) {
    this.code = code;
    this.desc = desc;
  }

  @EnumConvert
  public static AppDefaultGroup getType(String code) {
    AppDefaultGroup[] values = values();
    for (AppDefaultGroup status : values) {
      if (String.valueOf(status.getCode()).equals(code)) {
        return status;
      }
    }
    return null;
  }

  @Override
  public String getCode() {
    return code;
  }

  @Override
  public String getDesc() {
    return desc;
  }
}
