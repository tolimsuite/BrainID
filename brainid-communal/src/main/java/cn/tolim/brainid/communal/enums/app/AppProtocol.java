package cn.tolim.brainid.communal.enums.app;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Locale;

public enum AppProtocol implements BaseEnum {
  OIDC("OIDC"),

  JWT("JWT"),

  FORM("FORM"),

  CAS("CAS"),

  SAML("SAML");

  @JsonValue private final String code;

  AppProtocol(String code) {
    this.code = code;
  }

  @Override
  public String getCode() {
    return code;
  }

  @Override
  public String getDesc() {
    return Messages.get("display.app_protocol." + name().toLowerCase(Locale.ROOT));
  }

  @EnumConvert
  public static AppProtocol getType(String code) {
    AppProtocol[] values = values();
    for (AppProtocol source : values) {
      if (String.valueOf(source.getCode()).equalsIgnoreCase(code)) {
        return source;
      }
    }
    return null;
  }
}
