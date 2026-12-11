package cn.tolim.brainid.protocol.jwt.endpoint.authentication;

import static cn.tolim.brainid.protocol.jwt.constant.JwtProtocolConstants.POST_LOGOUT_REDIRECT_URI;
import static cn.tolim.brainid.protocol.jwt.endpoint.JwtAuthenticationEndpointUtils.throwError;

import cn.tolim.brainid.application.core.context.ApplicationContext;
import cn.tolim.brainid.application.core.context.ApplicationContextHolder;
import cn.tolim.brainid.application.jwt.model.JwtProtocolConfig;
import cn.tolim.brainid.protocol.jwt.authentication.JwtLogoutAuthenticationToken;
import cn.tolim.brainid.protocol.jwt.exception.JwtError;
import cn.tolim.brainid.support.i18n.Messages;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.web.authentication.AuthenticationConverter;

public final class JwtLogoutAuthenticationConverter implements AuthenticationConverter {
  private static final Authentication ANONYMOUS_AUTHENTICATION =
      new AnonymousAuthenticationToken(
          "anonymous", "anonymousUser", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS"));

  @Override
  public Authentication convert(HttpServletRequest request) {

    String[] redirectParameters = request.getParameterValues(POST_LOGOUT_REDIRECT_URI);
    if (redirectParameters == null || redirectParameters.length != 1) {
      throwError(
          new JwtError(
              OAuth2ErrorCodes.INVALID_REQUEST,
              Messages.get(
                  "error.protocol.jwt.logout_parameter_invalid", POST_LOGOUT_REDIRECT_URI)));
    }
    ApplicationContext context = ApplicationContextHolder.getApplicationContext();
    if (context == null || context.getConfig() == null) {
      throwError(
          new JwtError(
              OAuth2ErrorCodes.INVALID_REQUEST,
              Messages.get("error.protocol.jwt.context_unavailable")));
    }
    JwtProtocolConfig config =
        (JwtProtocolConfig) context.getConfig().get(JwtProtocolConfig.class.getName());
    if (config == null) {
      throwError(
          new JwtError(
              OAuth2ErrorCodes.INVALID_REQUEST,
              Messages.get("error.protocol.jwt.config_unavailable")));
    }
    String postLogoutRedirectUri = request.getParameter(POST_LOGOUT_REDIRECT_URI);
    String sessionId = null;
    HttpSession session = request.getSession(false);
    if (session != null) {
      sessionId = session.getId();
    }

    Authentication principal = SecurityContextHolder.getContext().getAuthentication();
    if (principal == null) {
      principal = ANONYMOUS_AUTHENTICATION;
    }
    return new JwtLogoutAuthenticationToken(principal, config, postLogoutRedirectUri, sessionId);
  }
}
