package cn.tolim.brainid.identitysource.feishu.enums;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.i18n.Messages;
import com.fasterxml.jackson.annotation.JsonValue;

public enum FeiShuEventType implements BaseEnum {
  URL_VERIFICATION("url_verification", "URL verification"),

  USER_ADD_ORG("contact.user.created_v3", "User created"),

  USER_MODIFY_ORG("contact.user.updated_v3", "User updated"),

  USER_LEAVE_ORG("contact.user.deleted_v3", "User deleted"),

  ORG_DEPT_CREATE("contact.department.created_v3", "Department created"),

  ORG_DEPT_MODIFY("contact.department.updated_v3", "Department updated"),

  ORG_DEPT_REMOVE("contact.department.deleted_v3", "Department deleted");

  @JsonValue private final String code;

  private final String name;

  FeiShuEventType(String code, String name) {
    this.code = code;
    this.name = name;
  }

  @Override
  public String getCode() {
    return code;
  }

  @Override
  public String getDesc() {
    return null;
  }

  public String getName() {
    return name;
  }

  public static FeiShuEventType getType(String code) {
    FeiShuEventType[] values = values();
    for (FeiShuEventType status : values) {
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
