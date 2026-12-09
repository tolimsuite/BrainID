package cn.tolim.brainid.communal.enums.account;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;

public enum OrganizationType implements BaseEnum {
  GROUP("group", "Group"),

  COMPANY("company", "Company"),

  DEPARTMENT("department", "Department"),

  UNIT("unit", "Unit");

  @JsonValue private final String code;

  private final String desc;

  OrganizationType(String code, String desc) {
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
  public static OrganizationType getType(String code) {
    OrganizationType[] values = values();
    for (OrganizationType status : values) {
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
