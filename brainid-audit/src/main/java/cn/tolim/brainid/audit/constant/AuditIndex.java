package cn.tolim.brainid.audit.constant;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

public final class AuditIndex {

  public static final String PREFIX = "brainid-audit-";

  public static final String SEARCH_PATTERN = PREFIX + "*";

  public static final String TEMPLATE_NAME = "brainid-audit-template";

  private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy.MM.dd");

  public static String dailyIndex(LocalDate date) {
    return PREFIX + DATE_FORMAT.format(date);
  }

  private AuditIndex() {}
}