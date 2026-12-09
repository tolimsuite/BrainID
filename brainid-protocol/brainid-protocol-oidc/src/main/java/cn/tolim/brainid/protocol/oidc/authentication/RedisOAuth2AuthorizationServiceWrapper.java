package cn.tolim.brainid.protocol.oidc.authentication;

import cn.tolim.brainid.application.core.context.ApplicationContextHolder;
import java.util.Objects;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;

@SuppressWarnings({"AlibabaServiceOrDaoClassShouldEndWithImpl", "AlibabaClassNamingShouldBeCamel"})
public class RedisOAuth2AuthorizationServiceWrapper extends RedisOAuth2AuthorizationService {

  public RedisOAuth2AuthorizationServiceWrapper(
      RedisOperations<String, String> redisOperations,
      RegisteredClientRepository clientRepository) {
    super(redisOperations, clientRepository);
  }

  @Override
  public void save(OAuth2Authorization authorization) {
    String appId = ApplicationContextHolder.getApplicationContext().getAppId();
    if (authorization.getRegisteredClientId().equals(String.valueOf(appId))) {
      super.save(authorization);
    }
  }

  @Override
  public void remove(OAuth2Authorization authorization) {
    String appId = ApplicationContextHolder.getApplicationContext().getAppId();
    if (authorization.getRegisteredClientId().equals(String.valueOf(appId))) {
      super.remove(authorization);
    }
  }

  @Override
  public OAuth2Authorization findById(String id) {
    OAuth2Authorization authorization = super.findById(id);
    if (!Objects.isNull(authorization)) {
      String appId = ApplicationContextHolder.getApplicationContext().getAppId();
      if (authorization.getRegisteredClientId().equals(String.valueOf(appId))) {
        return authorization;
      }
    }
    return null;
  }

  @Override
  public OAuth2Authorization findByToken(String token, OAuth2TokenType tokenType) {
    OAuth2Authorization authorization = super.findByToken(token, tokenType);
    if (!Objects.isNull(authorization)) {
      String appId = ApplicationContextHolder.getApplicationContext().getAppId();
      if (authorization.getRegisteredClientId().equals(String.valueOf(appId))) {
        return authorization;
      }
    }
    return null;
  }
}
