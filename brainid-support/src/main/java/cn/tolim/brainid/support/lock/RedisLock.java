package cn.tolim.brainid.support.lock;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

@Component
public class RedisLock {

  private static final DefaultRedisScript<Long> RELEASE =
      new DefaultRedisScript<>(
          "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else"
              + " return 0 end",
          Long.class);

  private static final DefaultRedisScript<Long> RENEW =
      new DefaultRedisScript<>(
          "if redis.call('get', KEYS[1]) == ARGV[1] then"
              + " return redis.call('pexpire', KEYS[1], ARGV[2]) else return 0 end",
          Long.class);

  private final StringRedisTemplate redis;

  private final LockRenewalScheduler renewalScheduler;

  public RedisLock(StringRedisTemplate redis, LockRenewalScheduler renewalScheduler) {
    this.redis = redis;
    this.renewalScheduler = renewalScheduler;
  }

  public String tryLock(String key, Duration ttl) {
    String token = UUID.randomUUID().toString();
    Boolean acquired = redis.opsForValue().setIfAbsent(key, token, ttl);
    return Boolean.TRUE.equals(acquired) ? token : null;
  }

  public Lease tryLockWithRenewal(String key, Duration ttl) {
    String token = tryLock(key, ttl);
    if (token == null) {
      return null;
    }
    return new RedisLockLease(this, renewalScheduler, key, token, ttl);
  }

  public void unlock(String key, String token) {
    if (token != null) {
      redis.execute(RELEASE, List.of(key), token);
    }
  }

  Long renew(String key, String token, Duration ttl) {
    return redis.execute(RENEW, List.of(key), token, Long.toString(ttl.toMillis()));
  }

  public interface Lease extends AutoCloseable {

    @Override
    void close();
  }
}
