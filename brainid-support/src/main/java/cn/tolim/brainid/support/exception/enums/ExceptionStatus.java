package cn.tolim.brainid.support.exception.enums;

import cn.tolim.brainid.support.i18n.Messages;

public enum ExceptionStatus {
  EX900000("EX900000", "error.status.ex900000"),

  EX900001("EX900001", "error.status.ex900001"),

  EX900002("EX900002", "error.status.ex900002"),

  EX900003("EX900003", "error.status.ex900003"),

  EX900004("EX900004", "error.status.ex900004"),

  EX900005("EX900005", "error.status.ex900005"),

  EX900006("EX900006", "error.status.ex900006"),

  EX900008("EX900008", "error.status.ex900008"),

  EX900009("EX900009", "error.status.ex900009"),

  EX000100("EX000100", "error.status.ex000100"),

  EX000101("EX000101", "error.status.ex000101"),

  EX000102("EX000102", "error.status.ex000102"),

  EX000103("EX000103", "error.status.ex000103"),

  EX000104("EX000104", "error.status.ex000104"),

  EX000105("EX000105", "error.status.ex000105"),

  EX000106("EX000106", "error.status.ex000106"),

  EX000107("EX000107", "error.status.ex000107"),

  EX000108("EX000108", "error.status.ex000108"),

  EX000109("EX000109", "error.status.ex000109"),

  EX000201("EX000201", "error.status.ex000201"),

  EX000202("EX000202", "error.status.ex000202"),

  EX000203("EX000203", "error.status.ex000203"),

  EX000205("EX000204", "error.status.ex000205");

  private final String code;

  private final String messageKey;

  ExceptionStatus(String code, String messageKey) {
    this.code = code;
    this.messageKey = messageKey;
  }

  public String getCode() {
    return code;
  }

  public String getMessage() {
    return Messages.get(messageKey);
  }
}
