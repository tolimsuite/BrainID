package cn.tolim.brainid.mgt.authentication;

import cn.tolim.brainid.support.i18n.Messages;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;

public class MgtOidcLoginFailureHandler implements AuthenticationFailureHandler {

  @Override
  public void onAuthenticationFailure(
      HttpServletRequest request, HttpServletResponse response, AuthenticationException exception)
      throws IOException, ServletException {
    response.sendError(
        HttpStatus.UNAUTHORIZED.value(),
        Messages.get("error.mgt.userdetails.invalid_username_or_password"));
  }
}
