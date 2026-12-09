package cn.tolim.brainid.openapi.exception.handler;

import cn.tolim.brainid.openapi.common.OpenApiResponse;
import cn.tolim.brainid.openapi.constant.OpenApiStatus;
import cn.tolim.brainid.openapi.exception.OpenApiException;
import jakarta.validation.ConstraintViolationException;
import lombok.AllArgsConstructor;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@AllArgsConstructor
@RestControllerAdvice
public class OpenApiGlobalExceptionHandler {

  @ExceptionHandler(value = Exception.class)
  public OpenApiResponse exception(Exception e) {
    return new OpenApiResponse(
        OpenApiStatus.INTERNAL_SERVER_ERROR.getCode(),
        OpenApiStatus.INTERNAL_SERVER_ERROR.getDesc());
  }

  @ExceptionHandler(value = ConstraintViolationException.class)
  public OpenApiResponse constraintViolationException(ConstraintViolationException e) {
    return new OpenApiResponse(OpenApiStatus.INVALID_PARAMETER.getCode(), e.getMessage());
  }

  @ExceptionHandler(value = OpenApiException.class)
  public OpenApiResponse exception(OpenApiException e) {
    return new OpenApiResponse(e.getCode(), e.getMessage());
  }
}
