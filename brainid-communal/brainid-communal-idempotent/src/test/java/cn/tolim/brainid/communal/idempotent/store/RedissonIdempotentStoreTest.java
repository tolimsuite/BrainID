package cn.tolim.brainid.communal.idempotent.store;

import org.junit.jupiter.api.Test;
import org.redisson.api.RBucket;
import org.redisson.api.RedissonClient;

import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class RedissonIdempotentStoreTest {

    private final RedissonClient redissonClient = mock(RedissonClient.class);
    private final RedissonIdempotentStore store = new RedissonIdempotentStore(redissonClient);

    @Test
    void acquiresKeyWithRedisSetIfAbsentAndTtl() {
        RBucket<Object> bucket = mock(RBucket.class);
        when(redissonClient.getBucket("brainid:idempotent:request:order:1")).thenReturn(bucket);
        when(bucket.trySet(Boolean.TRUE, 60L, TimeUnit.SECONDS)).thenReturn(true);

        boolean acquired = store.tryAcquire("brainid:idempotent:request:order:1", 60L);

        assertThat(acquired).isTrue();
        verify(bucket).trySet(Boolean.TRUE, 60L, TimeUnit.SECONDS);
    }

    @Test
    void returnsFalseWhenKeyAlreadyExists() {
        RBucket<Object> bucket = mock(RBucket.class);
        when(redissonClient.getBucket("brainid:idempotent:request:order:1")).thenReturn(bucket);
        when(bucket.trySet(Boolean.TRUE, 300L, TimeUnit.SECONDS)).thenReturn(false);

        boolean acquired = store.tryAcquire("brainid:idempotent:request:order:1", 300L);

        assertThat(acquired).isFalse();
    }

    @Test
    void rejectsBlankKey() {
        assertThatThrownBy(() -> store.tryAcquire(" ", 60L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("key");
    }

    @Test
    void rejectsNonPositiveTimeout() {
        assertThatThrownBy(() -> store.tryAcquire("brainid:idempotent:request:order:1", 0L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("timeout");
    }
}
