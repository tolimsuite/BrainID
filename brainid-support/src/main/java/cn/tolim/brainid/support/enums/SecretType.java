package cn.tolim.brainid.support.enums;

import cn.tolim.brainid.support.constant.BrainIdConstants;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

@Getter
public enum SecretType implements BaseEnum {
  LOGIN("login", BrainIdConstants.BRAINID_LOGIN_SECRET, "Login secret"),

  ENCRYPT("encrypt", BrainIdConstants.BRAINID_ENCRYPT_SECRET, "Encryption secret");

  @JsonValue private final String code;

  private final String key;

  private final String desc;

  SecretType(String code, String key, String desc) {
    this.code = code;
    this.key = key;
    this.desc = desc;
  }

  @EnumConvert
  public static SecretType getType(String code) {
    for (SecretType type : values()) {
      if (type.code.equals(code)) {
        return type;
      }
    }
    return null;
  }

  @Override
  public String toString() {
    return code;
  }
}
