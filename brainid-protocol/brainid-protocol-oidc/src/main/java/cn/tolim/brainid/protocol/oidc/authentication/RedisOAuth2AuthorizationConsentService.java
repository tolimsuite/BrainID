package cn.tolim.brainid.protocol.oidc.authentication;

import static cn.tolim.brainid.support.constant.BrainIdConstants.COLON;

import java.util.concurrent.TimeUnit;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationConsent;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationConsentService;
import org.springframework.util.Assert;

@SuppressWarnings({"AlibabaClassNamingShouldBeCamel", "AlibabaServiceOrDaoClassShouldEndWithImpl"})
public class RedisOAuth2AuthorizationConsentService implements OAuth2AuthorizationConsentService {

  private final RedisTemplate<String, Object> redisTemplate;

  private static final Long TIMEOUT = 10L;

  public RedisOAuth2AuthorizationConsentService(RedisTemplate<String, Object> redisTemplate) {
    this.redisTemplate = redisTemplate;
  }

  @Override
  public void save(OAuth2AuthorizationConsent authorizationConsent) {
    Assert.notNull(authorizationConsent, "authorizationConsent cannot be null");
    redisTemplate
        .opsForValue()
        .set(buildKey(authorizationConsent), authorizationConsent, TIMEOUT, TimeUnit.MINUTES);
  }

  @Override
  public void remove(OAuth2AuthorizationConsent authorizationConsent) {
    Assert.notNull(authorizationConsent, "authorizationConsent cannot be null");
    redisTemplate.delete(buildKey(authorizationConsent));
  }

  @Override
  public OAuth2AuthorizationConsent findById(String registeredClientId, String principalName) {
    Assert.hasText(registeredClientId, "registeredClientId cannot be empty");
    Assert.hasText(principalName, "principalName cannot be empty");
    return (OAuth2AuthorizationConsent)
        redisTemplate.opsForValue().get(buildKey(registeredClientId, principalName));
  }

  private static String buildKey(String registeredClientId, String principalName) {
    return "token" + COLON + "consent" + COLON + registeredClientId + COLON + principalName;
  }

  private static String buildKey(OAuth2AuthorizationConsent authorizationConsent) {
    return buildKey(
        authorizationConsent.getRegisteredClientId(), authorizationConsent.getPrincipalName());
  }
}
