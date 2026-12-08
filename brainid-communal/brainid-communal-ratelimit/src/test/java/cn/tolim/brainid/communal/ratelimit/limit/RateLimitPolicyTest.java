package cn.tolim.brainid.communal.ratelimit.limit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Duration;

import org.junit.jupiter.api.Test;

class RateLimitPolicyTest {

    @Test
    void acceptsPositiveLimitAndWindow() {
        RateLimitPolicy policy = new RateLimitPolicy(5, Duration.ofMinutes(1));

        assertThat(policy.limit()).isEqualTo(5);
        assertThat(policy.window()).isEqualTo(Duration.ofMinutes(1));
    }

    @Test
    void rejectsNonPositiveLimit() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new RateLimitPolicy(0, Duration.ofMinutes(1)))
                .withMessage("limit must be at least 1: 0");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new RateLimitPolicy(-1, Duration.ofMinutes(1)))
                .withMessage("limit must be at least 1: -1");
    }

    @Test
    void rejectsNonPositiveWindow() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new RateLimitPolicy(5, null))
                .withMessage("window must be positive but was null");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new RateLimitPolicy(5, Duration.ZERO))
                .withMessage("window must be positive but was PT0S");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new RateLimitPolicy(5, Duration.ofSeconds(-1)))
                .withMessage("window must be positive but was PT-1S");
    }

    @Test
    void rejectsWindowShorterThanOneMillisecond() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new RateLimitPolicy(5, Duration.ofNanos(999_999)))
                .withMessage("window must be positive but was PT0.000999999S");
    }
}