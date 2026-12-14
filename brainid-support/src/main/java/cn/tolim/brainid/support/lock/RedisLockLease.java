package cn.tolim.brainid.support.lock;

import cn.tolim.brainid.support.i18n.Messages;
import java.time.Duration;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class RedisLockLease implements RedisLock.Lease {

  private static final Logger logger = LoggerFactory.getLogger(RedisLockLease.class);

  private static final Duration MIN_RENEWAL_DELAY = Duration.ofMillis(1);

  private final RedisLock redisLock;

  private final String key;

  private final String token;

  private final Duration ttl;

  private final AtomicBoolean closed = new AtomicBoolean();

  private final ScheduledFuture<?> renewal;

  RedisLockLease(
      RedisLock redisLock,
      LockRenewalScheduler renewalScheduler,
      String key,
      String token,
      Duration ttl) {
    this.redisLock = redisLock;
    this.key = key;
    this.token = token;
    this.ttl = ttl;
    Duration renewalDelay = ttl.dividedBy(3);
    if (renewalDelay.isZero() || renewalDelay.isNegative()) {
      renewalDelay = MIN_RENEWAL_DELAY;
    }
    this.renewal = renewalScheduler.scheduleWithFixedDelay(this::renew, renewalDelay);
  }

  private void renew() {
    if (closed.get()) {
      return;
    }
    try {
      Long result = redisLock.renew(key, token, ttl);
      if (!Long.valueOf(1L).equals(result)) {
        renewal.cancel(false);
      }
    } catch (RuntimeException e) {
      logger.warn(Messages.get("log.support.lock.renew_failed", key), e);
    }
  }

  @Override
  public void close() {
    if (closed.compareAndSet(false, true)) {
      renewal.cancel(false);
      redisLock.unlock(key, token);
    }
  }
}
