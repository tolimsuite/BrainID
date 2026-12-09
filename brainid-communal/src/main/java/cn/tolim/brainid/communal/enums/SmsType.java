package cn.tolim.brainid.communal.enums;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

public enum SmsType implements BaseEnum {
  BIND_PHONE("bind_phone", "Bind phone", MessageCategory.CODE),

  BIND_PHONE_SUCCESS("bind_phone_success", "Phone bound", MessageCategory.CODE),

  UPDATE_PHONE("update_phone", "Update phone", MessageCategory.CODE),

  FORGET_PASSWORD("forget_password", "Forgot password", MessageCategory.CODE),

  UPDATE_PASSWORD("update_password", "Change password", MessageCategory.CODE),

  RESET_PASSWORD("reset_password", "Reset password", MessageCategory.NOTICE),

  RESET_PASSWORD_SUCCESS("reset_password_success", "Password reset", MessageCategory.NOTICE),

  LOGIN("login", "Login verification", MessageCategory.CODE),

  WELCOME_SMS("welcome_sms", "Welcome SMS", MessageCategory.NOTICE),

  PASSWORD_SOON_EXPIRED_REMIND(
      "password_soon_expired_remind", "Password expiration reminder", MessageCategory.NOTICE);

  @JsonValue private final String code;

  private final String desc;

  @Getter private final MessageCategory category;

  SmsType(String code, String desc, MessageCategory category) {
    this.code = code;
    this.desc = desc;
    this.category = category;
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
