package cn.tolim.brainid.identitysource.dingtalk.enums;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.i18n.Messages;
import com.fasterxml.jackson.annotation.JsonValue;

public enum DingTalkEventType implements BaseEnum {
  CHECK_URL("check_url", "URL verification"),

  USER_ADD_ORG("user_add_org", "User added to organization"),

  USER_MODIFY_ORG("user_modify_org", "User updated"),

  USER_LEAVE_ORG("user_leave_org", "User left organization"),

  USER_ACTIVE_ORG("user_active_org", "User activated in organization"),

  ORG_DEPT_CREATE("org_dept_create", "Department created"),

  ORG_DEPT_MODIFY("org_dept_modify", "Department updated"),

  ORG_DEPT_REMOVE("org_dept_remove", "Department removed");

  @JsonValue private final String code;

  private final String name;

  DingTalkEventType(String code, String name) {
    this.code = code;
    this.name = name;
  }

  @Override
  public String getCode() {
    return code;
  }

  @Override
  public String getDesc() {
    return name;
  }

  public String getName() {
    return name;
  }

  public static DingTalkEventType getType(String code) {
    DingTalkEventType[] values = values();
    for (DingTalkEventType status : values) {
      if (String.valueOf(status.getCode()).equals(code)) {
        return status;
      }
    }
    throw new IllegalArgumentException(Messages.get("error.identity_source.event_type.not_found"));
  }

  @Override
  public String toString() {
    return this.code;
  }
}
