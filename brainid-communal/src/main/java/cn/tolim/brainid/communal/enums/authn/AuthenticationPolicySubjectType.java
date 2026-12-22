package cn.tolim.brainid.communal.enums.authn;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;

public enum AuthenticationPolicySubjectType implements BaseEnum {
  USER("USER"),
  USER_GROUP("USER_GROUP"),
  ORGANIZATION("ORGANIZATION");

  @JsonValue private final String code;

  AuthenticationPolicySubjectType(String code) {
    this.code = code;
  }

  @Override
  public String getCode() {
    return code;
  }

  @Override
  public String getDesc() {
    return Messages.get("display.authn.policy.subject_type." + code.toLowerCase());
  }

  @EnumConvert
  public static AuthenticationPolicySubjectType getType(String code) {
    for (AuthenticationPolicySubjectType value : values()) {
      if (value.code.equals(code)) {
        return value;
      }
    }
    return null;
  }
}
