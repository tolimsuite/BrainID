package cn.tolim.brainid.communal.enums.authn;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;

public enum AuthenticationPolicyRegionScope implements BaseEnum {
  UNLIMITED("UNLIMITED"),
  INSIDE("INSIDE"),
  OUTSIDE("OUTSIDE");

  @JsonValue private final String code;

  AuthenticationPolicyRegionScope(String code) {
    this.code = code;
  }

  @Override
  public String getCode() {
    return code;
  }

  @Override
  public String getDesc() {
    return Messages.get("display.authn.policy.region_scope." + code.toLowerCase());
  }

  @EnumConvert
  public static AuthenticationPolicyRegionScope getType(String code) {
    for (AuthenticationPolicyRegionScope value : values()) {
      if (value.code.equals(code)) {
        return value;
      }
    }
    return null;
  }
}
