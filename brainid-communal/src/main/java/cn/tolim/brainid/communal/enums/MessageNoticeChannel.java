package cn.tolim.brainid.communal.enums;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;

public enum MessageNoticeChannel implements BaseEnum {
  MAIL("mail"),

  SMS("sms");

  @JsonValue private final String code;

  MessageNoticeChannel(String code) {
    this.code = code;
  }

  @Override
  public String getCode() {
    return code;
  }

  @Override
  public String getDesc() {
    return Messages.get("display.message_channel." + code);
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
