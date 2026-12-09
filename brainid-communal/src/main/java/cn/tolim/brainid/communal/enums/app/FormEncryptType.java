package cn.tolim.brainid.communal.enums.app;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;

public enum FormEncryptType implements BaseEnum {
  AES("aes", "AES encryption"),

  MD5("md5", "MD5 digest"),

  BASE64("base64", "Base64 encoding");

  @JsonValue private final String code;

  private final String desc;

  FormEncryptType(String code, String desc) {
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
  public static FormEncryptType getType(String code) {
    if (code == null) {
      return null;
    }
    FormEncryptType[] values = values();
    for (FormEncryptType status : values) {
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
