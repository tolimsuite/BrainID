package cn.tolim.brainid.communal.enums;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;

public enum MessageCategory implements BaseEnum {
  CODE("code", "Verification code"),

  NOTICE("notice", "Notification");

  @JsonValue private final String code;

  private final String desc;

  MessageCategory(String code, String desc) {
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
  public static MessageCategory getType(String code) {
    MessageCategory[] values = values();
    for (MessageCategory status : values) {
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
