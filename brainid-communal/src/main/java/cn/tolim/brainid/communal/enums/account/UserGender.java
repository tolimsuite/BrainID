package cn.tolim.brainid.communal.enums.account;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;

public enum UserGender implements BaseEnum {
  MALE("1", "Male"),

  FEMALE("0", "Female"),

  UNKNOWN("-1", "Unknown");

  @JsonValue private final String code;
  private final String desc;

  UserGender(String code, String desc) {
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
  public static UserGender getType(String code) {
    UserGender[] values = values();
    for (UserGender status : values) {
      if (String.valueOf(status.getCode()).equals(code)) {
        return status;
      }
    }
    throw new NullPointerException(Messages.get("error.communal.enum.gender_not_found"));
  }
}
