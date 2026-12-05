package cn.tolim.brainid.communal.data.event;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class DeliveryRetryTest {

    private static final Instant NOW = Instant.parse("2026-01-05T09:00:00Z");

    @Test
    void backsOffExponentiallyUpToEightAttempts() {
        assertThat(DeliveryRetry.afterFailure(0, NOW))
                .isEqualTo(new DeliveryRetry.Outcome(DeliveryStatus.FAILED, 1,
                        NOW.plusSeconds(60)));
        assertThat(DeliveryRetry.afterFailure(1, NOW))
                .isEqualTo(new DeliveryRetry.Outcome(DeliveryStatus.FAILED, 2,
                        NOW.plusSeconds(120)));
        assertThat(DeliveryRetry.afterFailure(2, NOW))
                .isEqualTo(new DeliveryRetry.Outcome(DeliveryStatus.FAILED, 3,
                        NOW.plusSeconds(240)));
        assertThat(DeliveryRetry.afterFailure(3, NOW))
                .isEqualTo(new DeliveryRetry.Outcome(DeliveryStatus.FAILED, 4,
                        NOW.plusSeconds(480)));
        assertThat(DeliveryRetry.afterFailure(4, NOW))
                .isEqualTo(new DeliveryRetry.Outcome(DeliveryStatus.FAILED, 5,
                        NOW.plusSeconds(960)));
        assertThat(DeliveryRetry.afterFailure(5, NOW))
                .isEqualTo(new DeliveryRetry.Outcome(DeliveryStatus.FAILED, 6,
                        NOW.plusSeconds(1920)));
    }

    @Test
    void capsTheRetryDelayAtOneHour() {
        assertThat(DeliveryRetry.afterFailure(6, NOW))
                .isEqualTo(new DeliveryRetry.Outcome(DeliveryStatus.FAILED, 7,
                        NOW.plusSeconds(3600)));
    }

    @Test
    void stopsRetryingAfterEightFailedAttempts() {
        assertThat(DeliveryRetry.afterFailure(7, NOW))
                .isEqualTo(new DeliveryRetry.Outcome(DeliveryStatus.DEAD, 8, null));
    }
}