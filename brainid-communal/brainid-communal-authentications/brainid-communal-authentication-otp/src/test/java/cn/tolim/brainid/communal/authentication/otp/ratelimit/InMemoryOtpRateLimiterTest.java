package cn.tolim.brainid.communal.authentication.otp.ratelimit;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class InMemoryOtpRateLimiterTest {

    private final InMemoryOtpRateLimiter limiter = new InMemoryOtpRateLimiter();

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
