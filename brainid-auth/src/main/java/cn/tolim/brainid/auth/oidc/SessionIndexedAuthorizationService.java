package cn.tolim.brainid.auth.oidc;

import cn.tolim.brainid.protocol.oidc.authentication.RedisOAuth2AuthorizationService;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.util.StringUtils;

public class SessionIndexedAuthorizationService extends RedisOAuth2AuthorizationService {

  private final SessionAuthorizationIndex sessionIndex;

  public SessionIndexedAuthorizationService(
      RedisOperations<String, String> redisOperations,
      RegisteredClientRepository clientRepository,
      SessionAuthorizationIndex sessionIndex) {
    super(redisOperations, clientRepository);
    this.sessionIndex = sessionIndex;
  }

  @Override
  public void save(OAuth2Authorization authorization) {
    super.save(authorization);
    String sessionId = sessionId(authorization);
    if (StringUtils.hasText(sessionId)) {
      sessionIndex.add(sessionId, authorization.getId());
    }
  }

  @Override
  public void remove(OAuth2Authorization authorization) {
    String sessionId = sessionId(authorization);
    if (StringUtils.hasText(sessionId)) {
      sessionIndex.remove(sessionId, authorization.getId());
    }
    super.remove(authorization);
  }

  private String sessionId(OAuth2Authorization authorization) {
    OAuth2Authorization.Token<OidcIdToken> idToken =
        authorization.getToken(OidcIdToken.class);
    return idToken == null ? null : idToken.getToken().getClaim("sid");
  }
}
