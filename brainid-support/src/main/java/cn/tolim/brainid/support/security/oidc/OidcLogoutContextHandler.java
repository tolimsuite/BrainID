package cn.tolim.brainid.support.security.oidc;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.logout.LogoutHandler;

public class OidcLogoutContextHandler implements LogoutHandler {

  @Override
  public void logout(
      HttpServletRequest request, HttpServletResponse response, Authentication authentication) {
    HttpSession session = request.getSession(false);
    if (session == null) {
      return;
    }
    Object idToken = session.getAttribute(OidcLogoutAttributes.ID_TOKEN_ATTRIBUTE);
    if (idToken != null) {
      request.setAttribute(OidcLogoutAttributes.ID_TOKEN_ATTRIBUTE, idToken);
    }
  }
}
