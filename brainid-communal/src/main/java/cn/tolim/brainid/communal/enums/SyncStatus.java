package cn.tolim.brainid.communal.enums;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;

public enum SyncStatus implements BaseEnum {
  SUCCESS("success", "Success"),

  FAIL("fail", "Failed"),

  SKIP("skip", "Skipped"),

  PENDING("pending", "Syncing");

  @JsonValue private final String code;

  private final String desc;

  SyncStatus(String code, String desc) {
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
  public static SyncStatus getStatus(String code) {
    SyncStatus[] values = values();
    for (SyncStatus status : values) {
      if (String.valueOf(status.getCode()).equals(code)) {
        return status;
      }
    }
    return null;
  }

  @Override
  public String toString() {
    return code;
  }
}
