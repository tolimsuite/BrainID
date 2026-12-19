package cn.tolim.brainid.openapi.constant;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.i18n.Messages;

public enum OpenApiStatus implements BaseEnum {
  SUCCESS("0", "error.open_api.success"),

  INVALID_PARAMETER("10001", "error.open_api.invalid_parameter"),

  INTERNAL_SERVER_ERROR("10002", "error.open_api.internal_server_error"),

  INVALID_CLIENT_ID_OR_SECRET("10003", "error.open_api.invalid_client_id_or_secret"),

  CLIENT_UNAUTHORIZED("10004", "error.open_api.client_unauthorized"),

  INVALID_ACCESS_TOKEN("10005", "error.open_api.invalid_access_token"),

  INSUFFICIENT_SCOPE("10006", "error.open_api.insufficient_scope"),

  ORGANIZATION_NOT_ALLOWED("10007", "error.open_api.organization_not_allowed"),

  USER_NOT_ALLOWED("10008", "error.open_api.user_not_allowed"),

  USER_NOT_EXIST("20001", "error.open_api.user_not_exist"),

  DEPARTMENT_NOT_EXIST("20002", "error.open_api.department_not_exist"),

  DEPARTMENT_HAS_SUB_DEPARTMENT("20004", "error.open_api.department_has_sub_department"),

  DEPARTMENT_HAS_USER("20005", "error.open_api.department_has_user"),

  MOBILE_NOT_VALID("20006", "error.open_api.mobile_not_valid"),

  NO_MOBILE_OR_EMAIL("20007", "error.open_api.no_mobile_or_email"),

  MOBILE_ALREADY_EXIST("20008", "error.open_api.mobile_already_exist"),

  EMAIL_ALREADY_EXIST("20009", "error.open_api.email_already_exist"),

  USERNAME_ALREADY_EXIST("20010", "error.open_api.username_already_exist"),
  ;

  private final String code;

  private final String messageKey;

  OpenApiStatus(String code, String messageKey) {
    this.code = code;
    this.messageKey = messageKey;
  }

  @Override
  public String getCode() {
    return code;
  }

  @Override
  public String getDesc() {
    return Messages.get(messageKey);
  }
}
