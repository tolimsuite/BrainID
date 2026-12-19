package cn.tolim.brainid.openapi.authorization.store;

import static cn.tolim.brainid.support.constant.BrainIdConstants.COLON;

import cn.tolim.brainid.openapi.authorization.AccessToken;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.redis.core.RedisTemplate;

public class RedisAccessTokenStore implements AccessTokenStore {

  @Override
  public void save(AccessToken accessToken) {

    redisTemplate
        .opsForValue()
        .set(
            getIndexKey(accessToken.getClientId()),
            accessToken.getValue(),
            accessToken.getExpiresIn(),
            TimeUnit.SECONDS);

    redisTemplate
        .opsForValue()
        .set(
            getAccessTokenKey(accessToken.getValue()),
            accessToken,
            accessToken.getExpiresIn(),
            TimeUnit.SECONDS);
  }

  @Override
  public void deleteByToken(String token) {
    AccessToken accessToken =
        (AccessToken) redisTemplate.opsForValue().get(getAccessTokenKey(token));
    if (!Objects.isNull(accessToken)) {

      redisTemplate.delete(getIndexKey(accessToken.getClientId()));

      redisTemplate.delete(getAccessTokenKey(token));
    }
  }

  @Override
  public AccessToken findByToken(String token) {
    return (AccessToken) redisTemplate.opsForValue().get(getAccessTokenKey(token));
  }

  @Override
  public AccessToken findByClientId(String clientId) {
    String index = (String) redisTemplate.opsForValue().get(getIndexKey(clientId));
    if (StringUtils.isNotEmpty(index)) {
      return (AccessToken) redisTemplate.opsForValue().get(getAccessTokenKey(index));
    }
    return null;
  }

  @Override
  public Long findRemainingExpiresIn(String token) {
    return redisTemplate.getExpire(getAccessTokenKey(token), TimeUnit.SECONDS);
  }

  private final RedisTemplate<Object, Object> redisTemplate;

  public static final String OPENAPI_TOKEN_KEY_PREFIX =
      "brainid" + COLON + "openapi" + COLON + "access_token" + COLON;
  public static final String INDEX_KEY_PREFIX =
      "brainid" + COLON + "openapi" + COLON + "index" + COLON;

  private static String getAccessTokenKey(String key) {
    return OPENAPI_TOKEN_KEY_PREFIX + key;
  }

  private static String getIndexKey(String key) {
    return INDEX_KEY_PREFIX + key;
  }

  public RedisAccessTokenStore(RedisTemplate<Object, Object> redisTemplate) {
    this.redisTemplate = redisTemplate;
  }
}
