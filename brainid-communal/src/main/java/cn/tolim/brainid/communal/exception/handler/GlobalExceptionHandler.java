package cn.tolim.brainid.communal.exception.handler;

import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import jakarta.validation.ConstraintViolationException;
import lombok.AllArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.web.WebProperties;
import org.springframework.boot.webmvc.error.DefaultErrorAttributes;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.util.WebUtils;

@AllArgsConstructor
@RestControllerAdvice
public class GlobalExceptionHandler {
  private static final Logger logger = LoggerFactory.getLogger(GlobalExceptionHandler.class);

  @ExceptionHandler(value = Exception.class)
  public ModelAndView exception(WebRequest request, Exception e) {
    request.setAttribute(
        WebUtils.ERROR_STATUS_CODE_ATTRIBUTE,
        HttpStatus.INTERNAL_SERVER_ERROR.value(),
        WebRequest.SCOPE_REQUEST);
    setExceptionAttribute(request, e);
    logger.error(Messages.get("log.communal.handler.unhandled_exception"), e);
    return new ModelAndView(webProperties.getError().getPath());
  }

  @ExceptionHandler(value = AccessDeniedException.class)
  public ModelAndView accessDeniedException(WebRequest request, AccessDeniedException e) {
    request.setAttribute(
        WebUtils.ERROR_STATUS_CODE_ATTRIBUTE,
        HttpStatus.FORBIDDEN.value(),
        WebRequest.SCOPE_REQUEST);
    logger.info(Messages.get("log.communal.handler.access_denied"));
    return new ModelAndView(webProperties.getError().getPath());
  }

  @ExceptionHandler(value = BrainIdException.class)
  public ModelAndView brainIdException(WebRequest request, BrainIdException e) {
    request.setAttribute(
        WebUtils.ERROR_STATUS_CODE_ATTRIBUTE, e.getHttpStatus().value(), WebRequest.SCOPE_REQUEST);
    if (e.getHttpStatus().is4xxClientError()) {
      logger.info(
          Messages.get("log.communal.handler.request_rejected", e.getHttpStatus().value()));
    } else {
      logger.error(Messages.get("log.communal.handler.request_failed"), e);
    }
    return new ModelAndView(webProperties.getError().getPath());
  }

  @ExceptionHandler(value = BindException.class)
  public ModelAndView bindException(WebRequest request, BindException e) {
    request.setAttribute(
        WebUtils.ERROR_STATUS_CODE_ATTRIBUTE,
        HttpStatus.BAD_REQUEST.value(),
        WebRequest.SCOPE_REQUEST);
    logger.info(Messages.get("log.communal.handler.validation_failed"));
    return new ModelAndView(webProperties.getError().getPath());
  }

  @ExceptionHandler(value = ConstraintViolationException.class)
  public ModelAndView constraintViolationException(
      WebRequest request, ConstraintViolationException e) {
    request.setAttribute(
        WebUtils.ERROR_STATUS_CODE_ATTRIBUTE,
        HttpStatus.BAD_REQUEST.value(),
        WebRequest.SCOPE_REQUEST);
    logger.info(Messages.get("log.communal.handler.constraint_violation"));
    return new ModelAndView(webProperties.getError().getPath());
  }

  private void setExceptionAttribute(WebRequest request, Exception exception) {
    request.setAttribute(WebUtils.ERROR_EXCEPTION_ATTRIBUTE, exception, WebRequest.SCOPE_REQUEST);
    request.setAttribute(
        DefaultErrorAttributes.class.getName() + ".ERROR", exception, WebRequest.SCOPE_REQUEST);
    request.setAttribute(
        WebUtils.ERROR_EXCEPTION_TYPE_ATTRIBUTE, exception.getClass(), WebRequest.SCOPE_REQUEST);
  }

  private final WebProperties webProperties;
}
