package cn.tolim.brainid.support.lock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

class RedisLockTest {

  private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
  private final LockRenewalScheduler renewalScheduler = mock(LockRenewalScheduler.class);
  private final RedisLock redisLock = new RedisLock(redis, renewalScheduler);

  @Test
  void renewsLeaseUntilItIsClosed() {
    ValueOperations<String, String> values = mock(ValueOperations.class);
    when(redis.opsForValue()).thenReturn(values);
    when(values.setIfAbsent(eq("lock-key"), any(String.class), eq(Duration.ofSeconds(30))))
        .thenReturn(true);
    ScheduledFuture<?> future = mock(ScheduledFuture.class);
    AtomicReference<Runnable> renewal = new AtomicReference<>();
    when(renewalScheduler.scheduleWithFixedDelay(
            any(Runnable.class), eq(Duration.ofSeconds(10))))
        .thenAnswer(
            invocation -> {
              renewal.set(invocation.getArgument(0));
              return future;
            });
    when(redis.execute(any(), eq(List.of("lock-key")), any(), eq("30000"))).thenReturn(1L);

    RedisLock.Lease lease = redisLock.tryLockWithRenewal("lock-key", Duration.ofSeconds(30));

    assertThat(lease).isNotNull();
    renewal.get().run();
    verify(redis).execute(any(), eq(List.of("lock-key")), any(), eq("30000"));

    lease.close();

    verify(future).cancel(false);
    verify(redis).execute(any(), eq(List.of("lock-key")), any());
  }

  @Test
  void doesNotScheduleRenewalWhenLockCannotBeAcquired() {
    ValueOperations<String, String> values = mock(ValueOperations.class);
    when(redis.opsForValue()).thenReturn(values);
    when(values.setIfAbsent(eq("lock-key"), any(String.class), eq(Duration.ofSeconds(30))))
        .thenReturn(false);

    RedisLock.Lease lease = redisLock.tryLockWithRenewal("lock-key", Duration.ofSeconds(30));

    assertThat(lease).isNull();
    verify(renewalScheduler, never())
        .scheduleWithFixedDelay(any(), eq(Duration.ofSeconds(10)));
  }

  @Test
  void usesPositiveRenewalDelayForShortTtl() {
    ValueOperations<String, String> values = mock(ValueOperations.class);
    when(redis.opsForValue()).thenReturn(values);
    when(values.setIfAbsent(eq("lock-key"), any(String.class), eq(Duration.ofNanos(2))))
        .thenReturn(true);
    ScheduledFuture<?> future = mock(ScheduledFuture.class);
    when(renewalScheduler.scheduleWithFixedDelay(any(Runnable.class), eq(Duration.ofMillis(1))))
        .thenAnswer(invocation -> future);

    RedisLock.Lease lease = redisLock.tryLockWithRenewal("lock-key", Duration.ofNanos(2));

    assertThat(lease).isNotNull();
    verify(renewalScheduler).scheduleWithFixedDelay(any(Runnable.class), eq(Duration.ofMillis(1)));
  }

  @Test
  void retriesRenewalAfterTransientRedisFailure() {
    ValueOperations<String, String> values = mock(ValueOperations.class);
    when(redis.opsForValue()).thenReturn(values);
    when(values.setIfAbsent(eq("lock-key"), any(String.class), eq(Duration.ofSeconds(30))))
        .thenReturn(true);
    ScheduledFuture<?> future = mock(ScheduledFuture.class);
    AtomicReference<Runnable> renewal = new AtomicReference<>();
    when(renewalScheduler.scheduleWithFixedDelay(any(Runnable.class), eq(Duration.ofSeconds(10))))
        .thenAnswer(
            invocation -> {
              renewal.set(invocation.getArgument(0));
              return future;
            });
    when(redis.execute(any(), eq(List.of("lock-key")), any(), eq("30000")))
        .thenThrow(new IllegalStateException("redis unavailable"))
        .thenReturn(1L);

    RedisLock.Lease lease = redisLock.tryLockWithRenewal("lock-key", Duration.ofSeconds(30));

    assertThat(lease).isNotNull();
    assertThatCode(() -> renewal.get().run()).doesNotThrowAnyException();
    renewal.get().run();
    verify(redis, times(2)).execute(any(), eq(List.of("lock-key")), any(), eq("30000"));
    lease.close();
  }
}
