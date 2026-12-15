package cn.tolim.brainid.communal.message.enums;

import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;
import java.io.Serializable;

public enum MailSafetyType implements Serializable {
  None("none"),

  SSL("ssl");

  @JsonValue private final String code;

  MailSafetyType(String code) {
    this.code = code;
  }

  @EnumConvert
  public static MailSafetyType getType(String code) {
    MailSafetyType[] values = values();
    for (MailSafetyType status : values) {
      if (String.valueOf(status.getCode()).equals(code)) {
        return status;
      }
    }
    throw new NullPointerException(Messages.get("error.communal.enum.type_not_found"));
  }

  public String getCode() {
    return code;
  }

  public String getDesc() {
    return Messages.get("display.mail_safety_type." + code);
  }

  @Override
  public String toString() {
    return code;
  }
}
