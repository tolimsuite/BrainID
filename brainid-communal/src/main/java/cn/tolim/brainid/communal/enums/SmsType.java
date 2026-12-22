package cn.tolim.brainid.communal.enums;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

public enum SmsType implements BaseEnum {
  BIND_PHONE("bind_phone", MessageCategory.CODE),

  BIND_PHONE_SUCCESS("bind_phone_success", MessageCategory.CODE),

  UPDATE_PHONE("update_phone", MessageCategory.CODE),

  FORGET_PASSWORD("forget_password", MessageCategory.CODE),

  UPDATE_PASSWORD("update_password", MessageCategory.CODE),

  RESET_PASSWORD("reset_password", MessageCategory.NOTICE),

  RESET_PASSWORD_SUCCESS("reset_password_success", MessageCategory.NOTICE),

  LOGIN("login", MessageCategory.CODE),

  MFA("mfa", MessageCategory.CODE),

  WELCOME_SMS("welcome_sms", MessageCategory.NOTICE),

  PASSWORD_SOON_EXPIRED_REMIND("password_soon_expired_remind", MessageCategory.NOTICE);

  @JsonValue private final String code;

  @Getter private final MessageCategory category;

  SmsType(String code, MessageCategory category) {
    this.code = code;
    this.category = category;
  }

  @Override
  public String getCode() {
    return code;
  }

  @Override
  public String getDesc() {
    return Messages.get("display.sms_type." + code);
  }

  @EnumConvert
  public static SmsType getType(String code) {
    SmsType[] values = values();
    for (SmsType status : values) {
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
