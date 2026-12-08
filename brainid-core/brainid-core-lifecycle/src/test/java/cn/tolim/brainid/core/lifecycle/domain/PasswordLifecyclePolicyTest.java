package cn.tolim.brainid.core.lifecycle.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Duration;

import org.junit.jupiter.api.Test;

class PasswordLifecyclePolicyTest {

    @Test
    void acceptsPositiveMaxAgeAndHistoryLength() {
        PasswordLifecyclePolicy policy = new PasswordLifecyclePolicy(Duration.ofDays(90), 5);

        assertThat(policy.maxAge()).isEqualTo(Duration.ofDays(90));
        assertThat(policy.historyLength()).isEqualTo(5);
    }

    @Test
    void rejectsMissingMaxAge() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PasswordLifecyclePolicy(null, 5))
                .withMessage("maxAge must be positive but was null");
    }

    @Test
    void rejectsNonPositiveMaxAge() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PasswordLifecyclePolicy(Duration.ZERO, 5))
                .withMessage("maxAge must be positive but was PT0S");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PasswordLifecyclePolicy(Duration.ofDays(-1), 5))
                .withMessageContaining("maxAge must be positive");
    }

    @Test
    void rejectsEmptyHistory() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PasswordLifecyclePolicy(Duration.ofDays(90), 0))
                .withMessage("historyLength must be at least 1: 0");
    }
}