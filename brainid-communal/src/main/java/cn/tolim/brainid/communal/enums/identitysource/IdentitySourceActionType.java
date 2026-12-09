package cn.tolim.brainid.communal.enums.identitysource;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;

public enum IdentitySourceActionType implements BaseEnum {
  INSERT("insert", "Insert"),

  UPDATE("update", "Update"),

  DELETE("delete", "Delete");

  @JsonValue private final String code;

  private final String desc;

  IdentitySourceActionType(String code, String desc) {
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
  public static IdentitySourceActionType getType(String code) {
    IdentitySourceActionType[] values = values();
    for (IdentitySourceActionType status : values) {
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
