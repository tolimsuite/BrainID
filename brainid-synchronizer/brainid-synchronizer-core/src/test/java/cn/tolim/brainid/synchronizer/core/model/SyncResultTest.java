package cn.tolim.brainid.synchronizer.core.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;

import org.junit.jupiter.api.Test;

class SyncResultTest {

    @Test
    void keepsCounts() {
        SyncResult result = new SyncResult(10, 3, 7);

        assertThat(result.scanned()).isEqualTo(10);
        assertThat(result.provisioned()).isEqualTo(3);
        assertThat(result.skipped()).isEqualTo(7);
        assertThat(result.failed()).isZero();
        assertThat(result.failures()).isEmpty();
    }

    @Test
    void keepsPartialFailures() {
        SyncFailure failure = new SyncFailure("feishu", "ou_1001", "LOGIN_NAME_TAKEN", "login name taken");

        SyncResult result = new SyncResult(4, 1, 2, List.of(failure));

        assertThat(result.failed()).isEqualTo(1);
        assertThat(result.failures()).containsExactly(failure);
    }

    @Test
    void rejectsNegativeScanned() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new SyncResult(-1, 0, 0))
                .withMessage("scanned must not be negative");
    }

    @Test
    void rejectsNegativeProvisioned() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new SyncResult(0, -1, 0))
                .withMessage("provisioned must not be negative");
    }

    @Test
    void rejectsNegativeSkipped() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new SyncResult(0, 0, -1))
                .withMessage("skipped must not be negative");
    }

    @Test
    void rejectsCountsThatDoNotAddUp() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new SyncResult(
                        4, 1, 1, List.of(new SyncFailure("dingtalk", "user-1", "CONFLICT", null))))
                .withMessageContaining("scanned must equal provisioned + skipped + failures");
    }
}