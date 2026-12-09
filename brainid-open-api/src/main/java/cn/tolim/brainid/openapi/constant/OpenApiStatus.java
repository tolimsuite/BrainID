package cn.tolim.brainid.openapi.constant;

import cn.tolim.brainid.support.enums.BaseEnum;

public enum OpenApiStatus implements BaseEnum {
  SUCCESS("0", "success"),

  INVALID_PARAMETER("10001", "invalid parameter"),

  INTERNAL_SERVER_ERROR("10002", "internal server error"),

  INVALID_CLIENT_ID_OR_SECRET("10003", "invalid client_id or client_secret"),

  CLIENT_UNAUTHORIZED("10004", "client unauthorized"),

  INVALID_ACCESS_TOKEN("10005", "invalid access_token"),

  USER_NOT_EXIST("20001", "user is not exist"),

  DEPARTMENT_NOT_EXIST("20002", "department is not exist"),

  DEPARTMENT_HAS_SUB_DEPARTMENT("20004", "department has sub department, cannot delete"),

  DEPARTMENT_HAS_USER("20005", "department has active members, cannot delete"),

  MOBILE_NOT_VALID("20006", "mobile is not valid"),

  NO_MOBILE_OR_EMAIL("20007", "fill in at least one mobile or email"),

  MOBILE_ALREADY_EXIST("20008", "mobile is already exist"),

  EMAIL_ALREADY_EXIST("20009", "email is already exist"),

  USERNAME_ALREADY_EXIST("20010", "username is already exist"),
  ;

  private final String code;
  private final String msg;

  OpenApiStatus(String code, String msg) {
    this.code = code;
    this.msg = msg;
  }

  @Override
  public String getCode() {
    return code;
  }

  @Override
  public String getDesc() {
    return msg;
  }
}
