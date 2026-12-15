package cn.tolim.brainid.communal.enums.app;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;

public enum SamlNameIdFormat implements BaseEnum {
  UNSPECIFIED("unspecified", "urn:oasis:names:tc:SAML:1.1:nameid-format:unspecified"),

  EMAIL("email", "urn:oasis:names:tc:SAML:1.1:nameid-format:emailAddress"),

  PERSISTENT("persistent", "urn:oasis:names:tc:SAML:2.0:nameid-format:persistent");

  @JsonValue private final String code;

  private final String uri;

  SamlNameIdFormat(String code, String uri) {
    this.code = code;
    this.uri = uri;
  }

  @Override
  public String getCode() {
    return code;
  }

  @Override
  public String getDesc() {
    return uri;
  }

  public String getUri() {
    return uri;
  }

  @EnumConvert
  public static SamlNameIdFormat getType(String code) {
    for (SamlNameIdFormat value : values()) {
      if (value.getCode().equals(code)) {
        return value;
      }
    }
    return null;
  }
}
