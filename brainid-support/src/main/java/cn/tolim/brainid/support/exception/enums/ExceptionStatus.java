package cn.tolim.brainid.support.exception.enums;

public enum ExceptionStatus {
  EX900000("EX900000", "Unknown error"),

  EX900001("EX900001", "System error; please try again later"),

  EX900002("EX900002", "Failed to load configuration"),

  EX900003("EX900003", "Parameter validation failed"),

  EX900004("EX900004", "Undefined error message"),

  EX900005("EX900005", "Digital signature verification failed"),

  EX900006("EX900006", "Invalid parameter type"),

  EX900007("EX900007", "Operation is not allowed in demo mode"),

  EX900008("EX900008", "Authorization failed"),

  EX900009("EX900009", "Database error"),

  EX000100("EX000100", "File upload failed"),

  EX000101("EX000101", "Invalid username or password"),

  EX000102("EX000102", "Invalid verification code"),

  EX000103("EX000103", "Account is locked; contact the administrator"),

  EX000104("EX000104", "Account is disabled; contact the administrator"),

  EX000105("EX000105", "No permission available; contact the administrator"),

  EX000106("EX000106", "Internal authentication service error; contact the administrator"),

  EX000107("EX000107", "User not found"),

  EX000108("EX000108", "User already bound"),

  EX000109("EX000109", "User not bound"),

  EX000201("EX000201", "Invalid parameter"),

  EX000202("EX000202", "System not initialized"),

  EX000203("EX000203", "Session has expired"),

  EX000205("EX000204", "System busy; please try again later");

  private String code;
  private String message;

  ExceptionStatus(String code, String message) {
    this.code = code;
    this.message = message;
  }

  public String getCode() {
    return code;
  }

  public void setCode(String code) {
    this.code = code;
  }

  public String getMessage() {
    return message;
  }

  public void setMessage(String message) {
    this.message = message;
  }
}
