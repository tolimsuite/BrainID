package cn.tolim.brainid.support.result;

import static cn.tolim.brainid.support.exception.BrainIdException.DEFAULT_EXCEPTION;

import cn.tolim.brainid.support.exception.enums.ExceptionStatus;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.trace.TraceUtils;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serial;
import java.io.Serializable;
import org.apache.commons.lang3.StringUtils;
import org.springframework.util.ObjectUtils;

@Schema(description = "API REST")
public class ApiRestResult<T> implements Serializable {

  public static final String SUCCESS = "200";
  @Serial private static final long serialVersionUID = -5396280450442040415L;

  @Schema(description = "Status")
  private String status;

  @Schema(description = "Message")
  private String message;

  @Schema(description = "Response body")
  private T result;

  @Schema(description = "Whether successful")
  private Boolean success;

  @Schema(description = "Request ID")
  private String requestId;

  public ApiRestResult() {}

  private ApiRestResult(String status, String message, T result) {
    this.status = status;
    this.message = message;
    this.result = result;
    this.success = status.equals(SUCCESS);
    this.requestId = TraceUtils.get();
  }

  public static <T> ApiRestResult<T> ok(T data) {
    return new ApiRestResult<>(SUCCESS, Messages.get("error.support.result.success"), data);
  }

  public static <T> ApiRestResult<T> ok() {
    return new ApiRestResult<>(SUCCESS, Messages.get("error.support.result.success"), null);
  }

  public static <T> ApiRestResult<T> err() {
    return new ApiRestResult<>(
        ExceptionStatus.EX900001.getCode(), ExceptionStatus.EX900001.getMessage(), null);
  }

  public static <T> ApiRestResult<T> err(T data) {
    return new ApiRestResult<>(
        ExceptionStatus.EX900001.getCode(), ExceptionStatus.EX900001.getMessage(), data);
  }

  public static <T> ApiRestResult<T> err(String msg, String code) {
    return new ApiRestResult<>(code, msg, null);
  }

  public static <T> RestResultBuilder<T> builder() {
    return new RestResultBuilder<>();
  }

  public ApiRestResult<T> result(T result) {
    this.result = result;
    return this;
  }

  public T getResult() {
    return result;
  }

  public String getStatus() {
    if (StringUtils.isBlank(status)) {
      return SUCCESS;
    }
    return status;
  }

  public Boolean getSuccess() {
    return success;
  }

  public void setSuccess(Boolean success) {
    this.success = success;
  }

  public String getRequestId() {
    return requestId;
  }

  public ApiRestResult<T> status(String status) {
    this.status = status;
    return this;
  }

  public String getMessage() {
    if (StringUtils.isBlank(message)) {
      return Messages.get("error.support.result.success");
    }
    return message;
  }

  public ApiRestResult<T> message(String msg) {
    this.message = msg;
    return this;
  }

  public ApiRestResult<T> success(Boolean success) {
    this.success = success;
    return this;
  }

  @Override
  public String toString() {
    return "ApiRestResult{"
        + "result="
        + result
        + ", status='"
        + status
        + '\''
        + ", message='"
        + message
        + '\''
        + "} "
        + super.toString();
  }

  public ApiRestResult<T> build() {
    return new ApiRestResult<>(this.status, this.message, this.result);
  }

  public static class RestResultBuilder<T> {
    private String status;
    private String message;
    private T result;

    RestResultBuilder() {}

    public RestResultBuilder<T> status(String status) {
      this.status = status;
      return this;
    }

    public RestResultBuilder<T> message(String message) {
      this.message = message;
      return this;
    }

    public RestResultBuilder<T> result(T result) {
      this.result = result;
      return this;
    }

    public ApiRestResult<T> build() {
      if (ObjectUtils.isEmpty(status)) {
        status = SUCCESS;
      }
      if (!StringUtils.equals(status, SUCCESS) && ObjectUtils.isEmpty(message)) {
        message = DEFAULT_EXCEPTION;
      }
      if (this.result instanceof Boolean) {
        if (this.result.equals(Boolean.FALSE)) {
          message = DEFAULT_EXCEPTION;
        }
      }
      return new ApiRestResult<>(this.status, this.message, this.result);
    }

    @Override
    public String toString() {
      return "RestResultBuilder{"
          + "status='"
          + status
          + '\''
          + ", message='"
          + message
          + '\''
          + ", result="
          + result
          + '}';
    }
  }
}
