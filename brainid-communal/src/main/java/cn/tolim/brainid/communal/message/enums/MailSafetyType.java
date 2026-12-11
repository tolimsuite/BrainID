package cn.tolim.brainid.communal.message.enums;

import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;
import java.io.Serializable;

public enum MailSafetyType implements Serializable {
  None("none", "None"),

  SSL("ssl", "SSL");

  @JsonValue private final String code;

  private final String desc;

  MailSafetyType(String code, String desc) {
    this.code = code;
    this.desc = desc;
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
    return desc;
  }

  @Override
  public String toString() {
    return code;
  }
}
