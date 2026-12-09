package cn.tolim.brainid.openapi.authorization;

import cn.tolim.brainid.openapi.authorization.store.AccessTokenStore;
import cn.tolim.brainid.openapi.constant.OpenApiStatus;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.util.Assert;

public class AccessTokenAuthenticationProvider implements AuthenticationProvider {

  private final Logger logger = LoggerFactory.getLogger(AccessTokenAuthenticationProvider.class);

  @Override
  public Authentication authenticate(Authentication authentication) throws AuthenticationException {
    String token = ((AccessTokenAuthenticationToken) authentication).getToken();
    AccessToken accessToken = accessTokenStore.findByToken(token);
    if (!Objects.isNull(accessToken)) {
      logger.info("Found access token session for client [{}]", accessToken.getClientId());
      return new AccessTokenAuthenticationToken(
          accessToken.getClientId(), accessToken.getValue(), true);
    }
    logger.info("No access token session found");
    throw new InvalidBearerTokenException(OpenApiStatus.INVALID_ACCESS_TOKEN.getDesc());
  }

  @Override
  public boolean supports(Class<?> authentication) {
    return AccessTokenAuthenticationToken.class.isAssignableFrom(authentication);
  }

  private final AccessTokenStore accessTokenStore;

  public AccessTokenAuthenticationProvider(AccessTokenStore accessTokenStore) {
    Assert.notNull(accessTokenStore, "token cannot be empty");
    this.accessTokenStore = accessTokenStore;
  }
}
