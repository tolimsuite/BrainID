package cn.tolim.brainid.communal.enums.account;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;

public enum OrganizationType implements BaseEnum {
  GROUP("group"),

  COMPANY("company"),

  DEPARTMENT("department"),

  UNIT("unit");

  @JsonValue private final String code;

  OrganizationType(String code) {
    this.code = code;
  }

  @Override
  public String getCode() {
    return code;
  }

  @Override
  public String getDesc() {
    return Messages.get("display.organization_type." + code);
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
