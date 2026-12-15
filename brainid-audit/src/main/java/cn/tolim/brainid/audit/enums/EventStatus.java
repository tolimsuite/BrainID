package cn.tolim.brainid.audit.enums;

import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;
public enum EventStatus {
  SUCCESS("success", "Success"),

  FAIL("fail", "Failed");

  @JsonValue private final String code;
  private final String desc;

  EventStatus(String code, String desc) {
    this.code = code;
    this.desc = desc;
  }

  @EnumConvert
  public static EventStatus getType(String code) {
    EventStatus[] values = values();
    for (EventStatus status : values) {
      if (String.valueOf(status.getCode()).equals(code)) {
        return status;
      }
    }
    return null;
  }

  public String getCode() {
    return code;
  }

  public String getDesc() {
    return cn.tolim.brainid.support.i18n.Messages.get("display.audit.event_status." + code);
  }
}
