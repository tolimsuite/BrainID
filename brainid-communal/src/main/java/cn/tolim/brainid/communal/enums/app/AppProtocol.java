package cn.tolim.brainid.communal.enums.app;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;

public enum AppProtocol implements BaseEnum {
  OIDC("OIDC", "OIDC"),

  JWT("JWT", "JWT"),

  FORM("FORM", "Form fill"),

  CAS("CAS", "CAS"),

  SAML("SAML", "SAML");

  @JsonValue private final String code;

  private final String desc;

  AppProtocol(String code, String desc) {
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
  public static AppProtocol getType(String code) {
    AppProtocol[] values = values();
    for (AppProtocol source : values) {
      if (String.valueOf(source.getCode()).equals(code)) {
        return source;
      }
    }
    return null;
  }
}
