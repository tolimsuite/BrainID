package cn.tolim.brainid.openapi.exception;

import cn.tolim.brainid.openapi.constant.OpenApiStatus;

public class OpenApiException extends RuntimeException {

  private final String code;
  private final String message;

  public OpenApiException(OpenApiStatus status) {
    super(status.getDesc());
    this.code = status.getCode();
    this.message = status.getDesc();
  }

  public String getCode() {
    return code;
  }

  @Override
  public String getMessage() {
    return message;
  }
}
