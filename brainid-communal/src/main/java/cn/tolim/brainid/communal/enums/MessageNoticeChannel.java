package cn.tolim.brainid.communal.enums;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;

public enum MessageNoticeChannel implements BaseEnum {
  MAIL("mail", "Email"),

  SMS("sms", "SMS");

  @JsonValue private final String code;

  private final String desc;

  MessageNoticeChannel(String code, String desc) {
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
  public static MessageNoticeChannel getType(String code) {
    MessageNoticeChannel[] values = values();
    for (MessageNoticeChannel status : values) {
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
