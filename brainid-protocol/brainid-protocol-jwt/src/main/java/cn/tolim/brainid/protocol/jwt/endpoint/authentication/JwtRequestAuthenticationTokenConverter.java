package cn.tolim.brainid.protocol.jwt.endpoint.authentication;

import static cn.tolim.brainid.protocol.jwt.constant.JwtProtocolConstants.JWT_ERROR_URI;
import static cn.tolim.brainid.protocol.jwt.constant.JwtProtocolConstants.TARGET_URL;

import cn.tolim.brainid.application.core.context.ApplicationContext;
import cn.tolim.brainid.application.core.context.ApplicationContextHolder;
import cn.tolim.brainid.application.jwt.model.JwtProtocolConfig;
import cn.tolim.brainid.protocol.jwt.authentication.JwtLoginAuthenticationToken;
import cn.tolim.brainid.protocol.jwt.exception.JwtAuthenticationException;
import cn.tolim.brainid.protocol.jwt.exception.JwtError;
import cn.tolim.brainid.protocol.jwt.exception.JwtErrorCodes;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.commons.collections4.MapUtils;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.AuthenticationConverter;

public final class JwtRequestAuthenticationTokenConverter implements AuthenticationConverter {
  private static final Authentication ANONYMOUS_AUTHENTICATION =
      new AnonymousAuthenticationToken(
          "anonymous", "anonymousUser", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS"));

  @Override
  public Authentication convert(HttpServletRequest request) {
    String targetUrl = request.getParameter(TARGET_URL);

    Authentication principal = SecurityContextHolder.getContext().getAuthentication();
    if (principal == null) {
      principal = ANONYMOUS_AUTHENTICATION;
    }
    ApplicationContext applicationContext = ApplicationContextHolder.getApplicationContext();
    if (applicationContext == null
        || MapUtils.isEmpty(applicationContext.getConfig())
            | !applicationContext.getConfig().containsKey(JwtProtocolConfig.class.getName())) {
      JwtError error = new JwtError(JwtErrorCodes.SERVER_ERROR, null, JWT_ERROR_URI);
      throw new JwtAuthenticationException(error);
    }
    JwtProtocolConfig config =
        (JwtProtocolConfig) applicationContext.getConfig().get(JwtProtocolConfig.class.getName());
    return new JwtLoginAuthenticationToken(principal, targetUrl, config);
  }
}
