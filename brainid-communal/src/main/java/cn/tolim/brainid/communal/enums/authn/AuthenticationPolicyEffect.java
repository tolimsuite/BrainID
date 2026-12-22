package cn.tolim.brainid.communal.enums.authn;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;

public enum AuthenticationPolicyEffect implements BaseEnum {
  ALLOW("ALLOW"),
  DENY("DENY");

  @JsonValue private final String code;

  AuthenticationPolicyEffect(String code) {
    this.code = code;
  }

  @Override
  public String getCode() {
    return code;
  }

  @Override
  public String getDesc() {
    return Messages.get("display.authn.policy.effect." + code.toLowerCase());
  }

  @EnumConvert
  public static AuthenticationPolicyEffect getType(String code) {
    for (AuthenticationPolicyEffect value : values()) {
      if (value.code.equals(code)) {
        return value;
      }
    }
    return null;
  }
}
