package cn.tolim.brainid.communal.enums.app;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;

public enum AppCertUsingType implements BaseEnum {
  OIDC_JWK("oidc_jwk", "OIDC JWK"),

  JWT_ENCRYPT("jwt_encrypt", "JWT encryption"),

  SAML_SIGNING("saml_signing", "SAML signing");

  @JsonValue private final String code;

  private final String desc;

  AppCertUsingType(String code, String desc) {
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
  public static AppCertUsingType getType(String code) {
    AppCertUsingType[] values = values();
    for (AppCertUsingType type : values) {
      if (String.valueOf(type.getCode()).equals(code)) {
        return type;
      }
    }
    return null;
  }
}
