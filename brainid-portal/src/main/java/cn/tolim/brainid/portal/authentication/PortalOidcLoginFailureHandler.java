package cn.tolim.brainid.portal.authentication;

import cn.tolim.brainid.support.i18n.Messages;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;

public class PortalOidcLoginFailureHandler implements AuthenticationFailureHandler {

  private static final Logger logger = LoggerFactory.getLogger(PortalOidcLoginFailureHandler.class);

  @Override
  public void onAuthenticationFailure(
      HttpServletRequest request, HttpServletResponse response, AuthenticationException exception)
      throws IOException, ServletException {
    logger.info(Messages.get("log.portal.oidc.login_failed", failureReason(exception)));
    response.sendError(
        HttpStatus.UNAUTHORIZED.value(),
        Messages.get("error.portal.userdetail.invalid_credentials"));
  }

  private static String failureReason(AuthenticationException exception) {
    if (exception instanceof OAuth2AuthenticationException oauth2Exception) {
      String description = oauth2Exception.getError().getDescription();
      return description == null
          ? oauth2Exception.getError().getErrorCode()
          : oauth2Exception.getError().getErrorCode() + ": " + description;
    }
    return exception.getClass().getSimpleName();
  }
}
