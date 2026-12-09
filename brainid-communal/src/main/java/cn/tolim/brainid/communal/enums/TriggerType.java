package cn.tolim.brainid.communal.enums;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;

public enum TriggerType implements BaseEnum {
  MANUAL("manual", "Manual trigger"),

  JOB("job", "Scheduled trigger");

  @JsonValue private final String code;
  private final String desc;

  TriggerType(String code, String desc) {
    this.code = code;
    this.desc = desc;
  }

  @Override
  public String getCode() {
    return code;
  }

  @Override
  public String getDesc() {
    return desc;
  }

  @EnumConvert
  public static TriggerType getType(String code) {
    TriggerType[] values = values();
    for (TriggerType status : values) {
      if (String.valueOf(status.getCode()).equals(code)) {
        return status;
      }
    }
    return null;
  }
}
