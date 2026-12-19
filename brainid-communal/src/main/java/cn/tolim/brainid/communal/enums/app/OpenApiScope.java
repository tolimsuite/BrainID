package cn.tolim.brainid.communal.enums.app;

import cn.tolim.brainid.support.enums.BaseEnum;
import com.fasterxml.jackson.annotation.JsonValue;

public enum OpenApiScope implements BaseEnum {
  USER_READ("user:read"),
  USER_WRITE("user:write"),
  ORGANIZATION_READ("organization:read"),
  ORGANIZATION_WRITE("organization:write"),
  APP_ACCOUNT_READ("app_account:read"),
  APP_ACCOUNT_WRITE("app_account:write");

  @JsonValue private final String code;

  OpenApiScope(String code) {
    this.code = code;
  }

  @Override
  public String getCode() {
    return code;
  }

  @Override
  public String getDesc() {
    return code;
  }

  public static boolean isValidCode(String code) {
    for (OpenApiScope scope : values()) {
      if (scope.code.equals(code)) {
        return true;
      }
    }
    return false;
  }

  @Override
  public String toString() {
    return code;
  }
}
