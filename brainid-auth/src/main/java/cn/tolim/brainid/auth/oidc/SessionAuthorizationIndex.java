package cn.tolim.brainid.auth.oidc;

import java.time.Duration;
import java.util.Set;
import org.springframework.data.redis.core.RedisOperations;

public class SessionAuthorizationIndex {

  private static final String SID_KEY_PREFIX = "brainid:oidc:internal:sid:";
  private static final Duration TTL = Duration.ofHours(8);

  private final RedisOperations<String, String> redisOperations;

  public SessionAuthorizationIndex(RedisOperations<String, String> redisOperations) {
    this.redisOperations = redisOperations;
  }

  public void add(String sessionId, String authorizationId) {
    String key = key(sessionId);
    redisOperations.opsForSet().add(key, authorizationId);
    redisOperations.expire(key, TTL);
  }

  public void remove(String sessionId, String authorizationId) {
    redisOperations.opsForSet().remove(key(sessionId), authorizationId);
  }

  public Set<String> authorizationIds(String sessionId) {
    Set<String> members = redisOperations.opsForSet().members(key(sessionId));
    return members == null ? Set.of() : members;
  }

  public void clear(String sessionId) {
    redisOperations.delete(key(sessionId));
  }

  private String key(String sessionId) {
    return SID_KEY_PREFIX + sessionId;
  }
}
