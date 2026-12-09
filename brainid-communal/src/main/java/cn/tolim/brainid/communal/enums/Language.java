package cn.tolim.brainid.communal.enums;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;

public enum Language implements BaseEnum {
  EN("en", "English"),

  ZH("zh", "Chinese");

  @JsonValue private final String locale;

  private final String desc;

  Language(String locale, String desc) {
    this.locale = locale;
    this.desc = desc;
  }

  public String getLocale() {
    return locale;
  }

  @Override
  public String getCode() {
    return locale;
  }

  @Override
  public String getDesc() {
    return desc;
  }

  @EnumConvert
  public static Language getType(String code) {
    Language[] values = values();
    for (Language status : values) {
      if (String.valueOf(status.getLocale()).equals(code)) {
        return status;
      }
    }
    return null;
  }

  @Override
  public String toString() {
    return this.getLocale();
  }
}
