package cn.tolim.brainid.openapi.common;

import cn.tolim.brainid.openapi.constant.OpenApiStatus;
import cn.tolim.brainid.support.trace.TraceUtils;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
public class OpenApiResponse<T> {

  @JsonProperty(value = "code")
  @Schema(description = "Code")
  private final String code;

  @JsonProperty(value = "msg")
  @Schema(description = "Code description")
  private final String msg;

  @JsonProperty(value = "result")
  @Schema(description = "Response result")
  private T result;

  @JsonProperty(value = "requestId")
  @Schema(description = "Request ID")
  private final String requestId;

  public OpenApiResponse(OpenApiStatus status) {
    this.code = status.getCode();
    this.msg = status.getDesc();
    this.requestId = TraceUtils.get();
  }

  public OpenApiResponse(String code, String message) {
    this.code = code;
    this.msg = message;
    this.requestId = TraceUtils.get();
  }

  public OpenApiResponse(OpenApiStatus status, T result) {
    this.code = status.getCode();
    this.msg = status.getDesc();
    this.result = result;
    this.requestId = TraceUtils.get();
  }

  public static OpenApiResponse<Void> success() {
    return new OpenApiResponse<>(OpenApiStatus.SUCCESS);
  }

  public static <T> OpenApiResponse<T> success(T result) {
    return new OpenApiResponse<>(OpenApiStatus.SUCCESS, result);
  }
}
