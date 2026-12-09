package cn.tolim.brainid.audit.enums;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public enum AuditTimeInterval {
  HOUR(DateTimeFormatter.ofPattern("HH:00")),

  DAY(DateTimeFormatter.ofPattern("dd")),

  MONTH(DateTimeFormatter.ofPattern("MM"));

  private final DateTimeFormatter formatter;

  AuditTimeInterval(DateTimeFormatter formatter) {
    this.formatter = formatter;
  }

  public String format(long epochMillis) {
    return formatter.format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()));
  }
}
