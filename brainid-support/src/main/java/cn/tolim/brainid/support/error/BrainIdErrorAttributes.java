package cn.tolim.brainid.support.error;

import static cn.tolim.brainid.support.exception.BrainIdException.BIND_EXCEPTION;
import static cn.tolim.brainid.support.exception.BrainIdException.CONSTRAINT_VIOLATION_EXCEPTION;
import static cn.tolim.brainid.support.exception.enums.ExceptionStatus.EX900009;

import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.trace.TraceUtils;
import cn.tolim.brainid.support.util.JsonUtils;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.util.Map;
import java.util.Set;
import org.springframework.boot.web.error.ErrorAttributeOptions;
import org.springframework.boot.webmvc.error.DefaultErrorAttributes;
import org.springframework.dao.DataAccessException;
import org.springframework.validation.BindException;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.context.request.WebRequest;

public class BrainIdErrorAttributes extends DefaultErrorAttributes {
  public static final String ERRORS = "errors";
  public static final String ERROR = "error";
  public static final String EXCEPTION = "exception";
  public static final String REQUEST_ID = "requestId";
  public static final String MESSAGE = "message";
  public static final String PATH = "path";
  public static final String STATUS = "status";
  public static final String TRACE = "trace";
  public static final String SUCCESS = "success";

  @Override
  public Map<String, Object> getErrorAttributes(WebRequest request, ErrorAttributeOptions options) {
    Throwable throwable = getError(request);
    Map<String, Object> attributes = super.getErrorAttributes(request, options);

    if (throwable instanceof BrainIdException) {
      attributes.put(MESSAGE, throwable.getMessage());
      attributes.put(STATUS, ((BrainIdException) throwable).getErrorCode());
    }

    if (throwable instanceof BindException) {
      BindingResult bindingResult = ((BindException) throwable).getBindingResult();
      StringBuilder buffer = new StringBuilder();

      for (FieldError error : bindingResult.getFieldErrors()) {
        buffer.append(error.getDefaultMessage()).append(",");
      }
      attributes.put(MESSAGE, buffer.substring(0, buffer.length() - 1));
      attributes.put(STATUS, BIND_EXCEPTION);
    }

    if (throwable instanceof ConstraintViolationException) {
      Set<ConstraintViolation<?>> constraintViolations =
          ((ConstraintViolationException) throwable).getConstraintViolations();
      StringBuffer errorMsg = new StringBuffer();
      constraintViolations.forEach(ex -> errorMsg.append(ex.getMessage()).append(","));
      attributes.put(MESSAGE, errorMsg.substring(0, errorMsg.length() - 1));
      attributes.put(STATUS, CONSTRAINT_VIOLATION_EXCEPTION);
    }

    if (throwable instanceof DataAccessException) {
      attributes.put(MESSAGE, EX900009.getMessage());
      attributes.put(STATUS, EX900009.getCode());
    }

    if (attributes.containsKey(ERRORS)) {
      attributes.put(ERRORS, JsonUtils.writeValueAsString((attributes.get(ERRORS))));
    }

    attributes.put(REQUEST_ID, TraceUtils.get());
    attributes.put(SUCCESS, false);
    return attributes;
  }
}
