package cn.tolim.brainid.communal.message.enums;

import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;
import java.io.Serializable;

public enum MessageType implements Serializable {
  MAIL("mail", "Email"),

  SMS("sms", "SMS");

  @JsonValue private final String code;

  private final String desc;

  MessageType(String code, String desc) {
    this.code = code;
    this.desc = desc;
  }

  public String getCode() {
    return code;
  }

  public String getDesc() {
    return desc;
  }

  @EnumConvert
  public static MessageType getType(String code) {
    MessageType[] values = values();
    for (MessageType status : values) {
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
