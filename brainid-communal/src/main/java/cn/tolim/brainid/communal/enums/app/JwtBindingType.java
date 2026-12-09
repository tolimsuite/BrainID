package cn.tolim.brainid.communal.enums.app;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;
import org.springframework.http.HttpMethod;

public enum JwtBindingType implements BaseEnum {
  REDIRECT("get", HttpMethod.GET, "Redirect"),

  POST("post", HttpMethod.POST, "Page request redirect");

  @JsonValue private final String code;

  private final HttpMethod httpMethod;

  private final String desc;

  JwtBindingType(String code, HttpMethod httpMethod, String desc) {
    this.code = code;
    this.httpMethod = httpMethod;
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

  public HttpMethod getHttpMethod() {
    return httpMethod;
  }

  @EnumConvert
  public static JwtBindingType getType(String code) {
    JwtBindingType[] values = values();
    for (JwtBindingType status : values) {
      if (String.valueOf(status.getCode()).equals(code)) {
        return status;
      }
    }
    return null;
  }

  @Override
  public String toString() {
    return this.code;
  }
}
