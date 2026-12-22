package cn.tolim.brainid.audit.enums;

import cn.tolim.brainid.support.exception.BadParamsException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;
public enum TargetType {
  USER("user", "User"),

  USER_DETAIL("user_detail", "User detail"),

  USER_GROUP("user_group", "User group"),

  USER_GROUP_MEMBER("user_group_member", "User group member"),

  IDENTITY_SOURCE("identity_source", "Identity source"),

  ORGANIZATION("organization", "Organization"),

  APPLICATION("application", "Application"),

  APPLICATION_ACCOUNT("application_account", "Application account"),

  SESSION("session", "Session management"),

  APP_PERMISSION_RESOURCE("app_permission_resource", "Application permission"),

  APP_PERMISSION_POLICY("app_permission_policy", "Application permission policy"),

  APP_PERMISSION_ROLE("app_permission_role", "Application permission role"),

  APP_GROUP("app_group", "Application group"),

  ROLE("role", "System role"),

  ADMINISTRATOR("administrator", "Administrator"),

  PASSWORD_POLICY("password_policy", "Password policy"),

  AUTHENTICATION_POLICY("authentication_policy", "Authentication policy"),

  MAIL_TEMPLATE("mail_template", "Mail template"),

  IDENTITY_PROVIDER("identity_provider", "Identity provider"),

  MGT("mgt", "MGT"),

  UC("uc", "UC"),

  USER_IDP("user_idp", "User third-party binding");

  @JsonValue private final String code;
  private final String desc;

  TargetType(String code, String desc) {
    this.code = code;
    this.desc = desc;
  }

  @EnumConvert
  public static TargetType getType(String code) {
    TargetType[] values = values();
    for (TargetType status : values) {
      if (String.valueOf(status.getCode()).equals(code)) {
        return status;
      }
    }
    throw new BadParamsException(Messages.get("error.audit.target_type.invalid"));
  }

  public String getCode() {
    return code;
  }

  public String getDesc() {
    return Messages.get("display.audit.target_type." + code);
  }
}
