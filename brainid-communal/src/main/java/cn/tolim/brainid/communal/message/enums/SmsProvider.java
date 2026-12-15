package cn.tolim.brainid.communal.message.enums;

import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;
import java.io.Serializable;

public enum SmsProvider implements Serializable {
  ALIYUN("aliyun"),

  TENCENT("tencent"),

  QINIU("qiniu");

  @JsonValue private final String code;

  SmsProvider(String code) {
    this.code = code;
  }

  public String getCode() {
    return code;
  }

  public String getDesc() {
    return Messages.get("display.sms_provider." + code);
  }

  @EnumConvert
  public static SmsProvider getType(String code) {
    SmsProvider[] values = values();
    for (SmsProvider status : values) {
      if (String.valueOf(status.getCode()).equals(code)) {
        return status;
      }
    }
    throw new NullPointerException(Messages.get("error.communal.enum.provider_not_found"));
  }

  @Override
  public String toString() {
    return this.code;
  }
}
