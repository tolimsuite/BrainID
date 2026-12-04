package cn.tolim.brainid.communal.authentication.otp.ratelimit;

import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import redis.clients.jedis.Jedis;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RedisOtpRateLimiterTest {

    private final Map<String, Long> counters = new HashMap<>();
    private RedisOtpRateLimiter limiter;

    @BeforeEach
    void setUp() {
        RedisConnectionFactory connectionFactory = mock(RedisConnectionFactory.class);
        Jedis jedis = mock(Jedis.class);
        when(connectionFactory.open()).thenReturn(jedis);
        when(jedis.eval(anyString(), anyList(), anyList())).thenAnswer(invocation -> {
            List<String> keys = invocation.getArgument(1);
            return counters.merge(keys.get(0), 1L, Long::sum);
        });
        doAnswer(invocation -> {
            counters.remove(invocation.getArgument(0));
            return 1L;
        }).when(jedis).del(anyString());
        limiter = new RedisOtpRateLimiter(connectionFactory);
    }

    @Test
    void allowsUpToTheLimitThenBlocks() {
        String scope = "test_limit";
        String key = "alice";

        assertThat(limiter.tryAcquire(scope, key, 5, 300)).isTrue();
        assertThat(limiter.tryAcquire(scope, key, 5, 300)).isTrue();
        assertThat(limiter.tryAcquire(scope, key, 5, 300)).isTrue();
        assertThat(limiter.tryAcquire(scope, key, 5, 300)).isTrue();
        assertThat(limiter.tryAcquire(scope, key, 5, 300)).isTrue();
        assertThat(limiter.tryAcquire(scope, key, 5, 300)).isFalse();
    }

    @Test
    void resetClearsTheWindow() {
        String scope = "test_reset";
        String key = "alice";
        assertThat(limiter.tryAcquire(scope, key, 1, 60)).isTrue();
        assertThat(limiter.tryAcquire(scope, key, 1, 60)).isFalse();

        limiter.reset(scope, key);

        assertThat(limiter.tryAcquire(scope, key, 1, 60)).isTrue();
    }

    @Test
    void differentScopesDoNotShareCounters() {
        assertThat(limiter.tryAcquire("test_scope_a", "alice", 1, 60)).isTrue();
        assertThat(limiter.tryAcquire("test_scope_b", "alice", 1, 60)).isTrue();
    }
}
