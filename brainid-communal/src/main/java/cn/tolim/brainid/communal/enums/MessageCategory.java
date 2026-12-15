package cn.tolim.brainid.communal.enums;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;

public enum MessageCategory implements BaseEnum {
  CODE("code"),

  NOTICE("notice");

  @JsonValue private final String code;

  MessageCategory(String code) {
    this.code = code;
  }

  @Override
  public String getCode() {
    return code;
  }

  @Override
  public String getDesc() {
    return Messages.get("display.message_category." + code);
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
