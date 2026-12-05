package cn.tolim.brainid.mgpt.sync;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CdcReconnectTest {

    @Test
    void doublesTheDelayForEachFailedAttempt() {
        assertThat(CdcReconnect.delayMillis(1)).isEqualTo(1_000L);
        assertThat(CdcReconnect.delayMillis(2)).isEqualTo(2_000L);
        assertThat(CdcReconnect.delayMillis(3)).isEqualTo(4_000L);
        assertThat(CdcReconnect.delayMillis(4)).isEqualTo(8_000L);
    }

    @Test
    void capsTheDelayAtTheMaximum() {
        assertThat(CdcReconnect.delayMillis(7)).isEqualTo(CdcReconnect.MAX_DELAY_MILLIS);
        assertThat(CdcReconnect.delayMillis(1000)).isEqualTo(CdcReconnect.MAX_DELAY_MILLIS);
    }

    @Test
    void rejectsAnAttemptCountBelowOne() {
        assertThatThrownBy(() -> CdcReconnect.delayMillis(0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("positive");
    }

    @Test
    void retriesOnlyWhileTheListenerIsRunning() {
        assertThat(CdcReconnect.shouldRetry(true, 1)).isTrue();
        assertThat(CdcReconnect.shouldRetry(false, 1)).isFalse();
        assertThat(CdcReconnect.shouldRetry(true, 0)).isFalse();
    }
}