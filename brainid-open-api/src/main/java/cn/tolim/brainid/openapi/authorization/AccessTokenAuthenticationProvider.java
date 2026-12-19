package cn.tolim.brainid.openapi.authorization;

import cn.tolim.brainid.communal.entity.app.AppEntity;
import cn.tolim.brainid.communal.repository.app.AppRepository;
import cn.tolim.brainid.openapi.authorization.store.AccessTokenStore;
import cn.tolim.brainid.openapi.constant.OpenApiStatus;
import cn.tolim.brainid.support.i18n.Messages;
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
    if (Objects.isNull(accessToken)) {
      logger.info(Messages.get("log.open_api.authorization.session_not_found"));
      throw new InvalidBearerTokenException(OpenApiStatus.INVALID_ACCESS_TOKEN.getDesc());
    }
    AppEntity app = appRepository.findByClientId(accessToken.getClientId()).orElse(null);
    if (Objects.isNull(app)) {
      logger.info(
          Messages.get(
              "log.open_api.authorization.application_not_found", accessToken.getClientId()));
      throw new InvalidBearerTokenException(OpenApiStatus.INVALID_ACCESS_TOKEN.getDesc());
    }
    if (!Boolean.TRUE.equals(app.getEnabled())) {
      logger.info(
          Messages.get(
              "log.open_api.authorization.application_disabled", accessToken.getClientId()));
      throw new InvalidBearerTokenException(OpenApiStatus.INVALID_ACCESS_TOKEN.getDesc());
    }
    logger.info(
        Messages.get("log.open_api.authorization.session_found", accessToken.getClientId()));
    return new AccessTokenAuthenticationToken(
        accessToken.getClientId(), accessToken.getValue(), true);
  }

  @Override
  public boolean supports(Class<?> authentication) {
    return AccessTokenAuthenticationToken.class.isAssignableFrom(authentication);
  }

  private final AccessTokenStore accessTokenStore;

  private final AppRepository appRepository;

  public AccessTokenAuthenticationProvider(
      AccessTokenStore accessTokenStore, AppRepository appRepository) {
    Assert.notNull(accessTokenStore, "token cannot be empty");
    Assert.notNull(appRepository, "appRepository cannot be null");
    this.accessTokenStore = accessTokenStore;
    this.appRepository = appRepository;
  }
}
