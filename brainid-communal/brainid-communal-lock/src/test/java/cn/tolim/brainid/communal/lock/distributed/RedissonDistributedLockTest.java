package cn.tolim.brainid.communal.lock.distributed;

import cn.tolim.brainid.communal.lock.config.LockProperties;
import cn.tolim.brainid.communal.lock.contract.LockAcquisitionException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class RedissonDistributedLockTest {

    private static final String KEY = "order:1";
    private static final String FULL_KEY = "brainid:lock:" + KEY;
    private static final long WAIT_MS = 100L;
    private static final long LEASE_MS = 2000L;

    private final RedissonClient redissonClient = mock(RedissonClient.class);
    private final RLock lock = mock(RLock.class);
    private final RedissonDistributedLock distributedLock =
            new RedissonDistributedLock(redissonClient, new LockProperties());

    @AfterEach
    void clearInterruptFlag() {
        Thread.interrupted();
    }

    @Test
    void tryLockUsesConfiguredMillisAndPrefixedKey() throws Exception {
        when(redissonClient.getLock(FULL_KEY)).thenReturn(lock);
        when(lock.tryLock(WAIT_MS, LEASE_MS, TimeUnit.MILLISECONDS)).thenReturn(true);

        boolean acquired = distributedLock.tryLock(KEY, WAIT_MS, LEASE_MS);

        assertThat(acquired).isTrue();
        verify(lock).tryLock(WAIT_MS, LEASE_MS, TimeUnit.MILLISECONDS);
    }

    @Test
    void tryLockReturnsFalseWhenLockIsUnavailable() throws Exception {
        when(redissonClient.getLock(FULL_KEY)).thenReturn(lock);
        when(lock.tryLock(WAIT_MS, LEASE_MS, TimeUnit.MILLISECONDS)).thenReturn(false);

        boolean acquired = distributedLock.tryLock(KEY, WAIT_MS, LEASE_MS);

        assertThat(acquired).isFalse();
    }

    @Test
    void tryLockRestoresInterruptAndFailsClearly() throws Exception {
        when(redissonClient.getLock(FULL_KEY)).thenReturn(lock);
        when(lock.tryLock(WAIT_MS, LEASE_MS, TimeUnit.MILLISECONDS))
                .thenThrow(new InterruptedException("interrupted"));

        assertThatThrownBy(() -> distributedLock.tryLock(KEY, WAIT_MS, LEASE_MS))
                .isInstanceOf(LockAcquisitionException.class)
                .hasMessageContaining(KEY);
        assertThat(Thread.currentThread().isInterrupted()).isTrue();
    }

    @Test
    void unlockOnlyReleasesLockHeldByCurrentThread() {
        when(redissonClient.getLock(FULL_KEY)).thenReturn(lock);
        when(lock.isHeldByCurrentThread()).thenReturn(true);

        distributedLock.unlock(KEY);

        verify(lock).unlock();
    }

    @Test
    void unlockDoesNotReleaseLockNotHeldByCurrentThread() {
        when(redissonClient.getLock(FULL_KEY)).thenReturn(lock);
        when(lock.isHeldByCurrentThread()).thenReturn(false);

        distributedLock.unlock(KEY);

        verify(lock, never()).unlock();
    }

    @Test
    void executeWithLockReturnsActionResultAndReleasesLock() throws Exception {
        when(redissonClient.getLock(FULL_KEY)).thenReturn(lock);
        when(lock.tryLock(WAIT_MS, LEASE_MS, TimeUnit.MILLISECONDS)).thenReturn(true);
        when(lock.isHeldByCurrentThread()).thenReturn(true);

        String result = distributedLock.executeWithLock(KEY, WAIT_MS, LEASE_MS, () -> "created");

        assertThat(result).isEqualTo("created");
        verify(lock).unlock();
    }

    @Test
    void executeWithLockReleasesLockWhenActionFails() throws Exception {
        when(redissonClient.getLock(FULL_KEY)).thenReturn(lock);
        when(lock.tryLock(WAIT_MS, LEASE_MS, TimeUnit.MILLISECONDS)).thenReturn(true);
        when(lock.isHeldByCurrentThread()).thenReturn(true);
        Supplier<String> action = () -> {
            throw new IllegalStateException("action failed");
        };

        assertThatThrownBy(() -> distributedLock.executeWithLock(KEY, WAIT_MS, LEASE_MS, action))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("action failed");
        verify(lock).unlock();
    }

    @Test
    void executeWithLockDoesNotRunActionWhenLockIsNotAcquired() throws Exception {
        when(redissonClient.getLock(FULL_KEY)).thenReturn(lock);
        when(lock.tryLock(WAIT_MS, LEASE_MS, TimeUnit.MILLISECONDS)).thenReturn(false);
        AtomicBoolean actionInvoked = new AtomicBoolean(false);

        assertThatThrownBy(() -> distributedLock.executeWithLock(KEY, WAIT_MS, LEASE_MS, () -> {
            actionInvoked.set(true);
            return "never";
        })).isInstanceOf(LockAcquisitionException.class);

        assertThat(actionInvoked).isFalse();
        verify(lock, never()).unlock();
    }
}
