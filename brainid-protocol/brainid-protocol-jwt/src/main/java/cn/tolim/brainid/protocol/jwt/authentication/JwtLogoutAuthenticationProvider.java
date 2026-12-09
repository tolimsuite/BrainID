package cn.tolim.brainid.protocol.jwt.authentication;

import static cn.tolim.brainid.protocol.jwt.constant.JwtProtocolConstants.JWT_ERROR_URI;
import static cn.tolim.brainid.protocol.jwt.exception.JwtErrorCodes.SERVER_ERROR;

import cn.tolim.brainid.application.jwt.model.JwtProtocolConfig;
import cn.tolim.brainid.protocol.jwt.exception.JwtAuthenticationException;
import cn.tolim.brainid.protocol.jwt.exception.JwtError;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;

public final class JwtLogoutAuthenticationProvider implements AuthenticationProvider {
  private final Logger logger = LoggerFactory.getLogger(JwtLogoutAuthenticationProvider.class);

  @Override
  public Authentication authenticate(Authentication authentication) throws AuthenticationException {
    JwtLogoutAuthenticationToken logoutAuthenticationToken =
        (JwtLogoutAuthenticationToken) authentication;
    JwtProtocolConfig config = logoutAuthenticationToken.getConfig();

    if (!StringUtils.equals(
        logoutAuthenticationToken.getPostLogoutRedirectUri(), config.getPostLogoutRedirectUri())) {
      logger.info(
          String.format(
              "Jwt logout: with post_logout_redirect_uri %s does not match supplied"
                  + " post_logout_redirect_uri %s.",
              logoutAuthenticationToken.getPostLogoutRedirectUri(),
              config.getPostLogoutRedirectUri()));
      JwtError error = new JwtError(SERVER_ERROR, "Invalid JWT logout request", JWT_ERROR_URI);
      throw new JwtAuthenticationException(error);
    }
    return authentication;
  }

  @Override
  public boolean supports(Class<?> authentication) {
    return JwtLogoutAuthenticationToken.class.isAssignableFrom(authentication);
  }
}
