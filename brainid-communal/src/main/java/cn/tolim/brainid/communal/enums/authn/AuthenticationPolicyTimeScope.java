package cn.tolim.brainid.communal.enums.authn;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;

public enum AuthenticationPolicyTimeScope implements BaseEnum {
  UNLIMITED("UNLIMITED"),
  CUSTOM("CUSTOM");

  @JsonValue private final String code;

  AuthenticationPolicyTimeScope(String code) {
    this.code = code;
  }

  @Override
  public String getCode() {
    return code;
  }

  @Override
  public String getDesc() {
    return Messages.get("display.authn.policy.time_scope." + code.toLowerCase());
  }

  @EnumConvert
  public static AuthenticationPolicyTimeScope getType(String code) {
    for (AuthenticationPolicyTimeScope value : values()) {
      if (value.code.equals(code)) {
        return value;
      }
    }
    return null;
  }
}
