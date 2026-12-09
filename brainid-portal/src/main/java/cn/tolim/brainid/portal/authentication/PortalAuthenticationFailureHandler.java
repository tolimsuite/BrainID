package cn.tolim.brainid.portal.authentication;

import static cn.tolim.brainid.support.constant.BrainIdConstants.CAPTCHA_CODE_SESSION;
import static cn.tolim.brainid.support.context.ServletContextService.isHtmlRequest;
import static cn.tolim.brainid.support.exception.enums.ExceptionStatus.EX000101;
import static jakarta.servlet.RequestDispatcher.*;
import static org.springframework.boot.web.servlet.support.ErrorPageFilter.ERROR_REQUEST_URI;

import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.enums.SecretType;
import cn.tolim.brainid.support.result.ApiRestResult;
import cn.tolim.brainid.support.util.HttpResponseUtils;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.web.ErrorProperties;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.WebAttributes;

public class PortalAuthenticationFailureHandler
    implements org.springframework.security.web.authentication.AuthenticationFailureHandler {

  private final Logger logger = LoggerFactory.getLogger(PortalAuthenticationFailureHandler.class);

  @Override
  public void onAuthenticationFailure(
      HttpServletRequest request, HttpServletResponse response, AuthenticationException exception)
      throws ServletException, IOException {
    boolean isHtmlRequest = isHtmlRequest(request);
    if (!isHtmlRequest) {

      ApiRestResult<String> result =
          ApiRestResult.<String>builder()
              .status(EX000101.getCode())
              .message(EX000101.getMessage())
              .build();
      request.getSession().removeAttribute(SecretType.LOGIN.getKey());
      request.getSession().removeAttribute(CAPTCHA_CODE_SESSION);
      request.setAttribute(WebAttributes.AUTHENTICATION_EXCEPTION, exception);
      HttpResponseUtils.flushResponseJson(response, HttpStatus.BAD_REQUEST.value(), result);

      return;
    }
    forwardToErrorPage(getErrorPath(), request, response, exception);
  }

  private void forwardToErrorPage(
      String path, HttpServletRequest request, HttpServletResponse response, Throwable ex)
      throws ServletException, IOException {
    if (logger.isErrorEnabled()) {
      String message =
          "Forwarding to error page from request "
              + getDescription(request)
              + " due to exception ["
              + ex.getMessage()
              + "]";
      logger.error(message, ex);
    }

    request.setAttribute(ERROR_STATUS_CODE, HttpStatus.BAD_REQUEST.value());
    request.setAttribute(ERROR_MESSAGE, EX000101.getMessage());
    request.setAttribute(ERROR_REQUEST_URI, request.getRequestURI());
    request.setAttribute(ERROR_EXCEPTION, ex);
    request.setAttribute(ERROR_EXCEPTION_TYPE, ex.getClass());
    response.reset();
    response.setStatus(HttpStatus.BAD_REQUEST.value());
    request.getRequestDispatcher(path).forward(request, response);
    request.removeAttribute(ERROR_EXCEPTION);
    request.removeAttribute(ERROR_EXCEPTION_TYPE);
  }

  protected String getDescription(HttpServletRequest request) {
    String pathInfo = (request.getPathInfo() != null) ? request.getPathInfo() : "";
    return "[" + request.getServletPath() + pathInfo + "]";
  }

  private String getErrorPath() {
    return ApplicationContextHelp.getBean(ErrorProperties.class).getPath();
  }
}
