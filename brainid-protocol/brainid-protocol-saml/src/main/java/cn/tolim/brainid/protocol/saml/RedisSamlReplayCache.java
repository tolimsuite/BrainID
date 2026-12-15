package cn.tolim.brainid.protocol.saml;

import static cn.tolim.brainid.protocol.saml.constant.SamlProtocolConstants.SAML_PROTOCOL_CACHE_PREFIX;

import cn.tolim.brainid.support.crypto.CryptoFacade;
import java.time.Duration;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.util.Assert;

public class RedisSamlReplayCache implements SamlReplayCache {

  private static final String REPLAY_KEY_PREFIX = SAML_PROTOCOL_CACHE_PREFIX + "replay:";
  private static final Duration TTL = Duration.ofMinutes(5);

  private final RedisOperations<String, String> redisOperations;

  public RedisSamlReplayCache(RedisOperations<String, String> redisOperations) {
    Assert.notNull(redisOperations, "redisOperations must not be null");
    this.redisOperations = redisOperations;
  }

  @Override
  public boolean markProcessed(String appId, String requestId) {
    String key = key(appId, requestId);
    Boolean acquired = redisOperations.opsForValue().setIfAbsent(key, "1", TTL);
    return Boolean.TRUE.equals(acquired);
  }

  private String key(String appId, String requestId) {
    return REPLAY_KEY_PREFIX + CryptoFacade.sha256Hex(appId + ":" + requestId);
  }
}
