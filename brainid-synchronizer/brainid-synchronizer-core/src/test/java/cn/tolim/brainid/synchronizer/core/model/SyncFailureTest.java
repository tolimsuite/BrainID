package cn.tolim.brainid.synchronizer.core.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class SyncFailureTest {

    @Test
    void keepsTheFailureDetails() {
        SyncFailure failure = new SyncFailure("feishu", "ou_1001", "LOGIN_NAME_TAKEN", "login name taken");

        assertThat(failure.provider()).isEqualTo("feishu");
        assertThat(failure.externalId()).isEqualTo("ou_1001");
        assertThat(failure.code()).isEqualTo("LOGIN_NAME_TAKEN");
        assertThat(failure.detail()).isEqualTo("login name taken");
    }

    @Test
    void rejectsABlankProvider() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new SyncFailure(" ", "ou_1001", "LOGIN_NAME_TAKEN", null))
                .withMessage("provider must not be blank");
    }

    @Test
    void rejectsABlankExternalId() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new SyncFailure("feishu", "", "LOGIN_NAME_TAKEN", null))
                .withMessage("externalId must not be blank");
    }

    @Test
    void rejectsABlankCode() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new SyncFailure("feishu", "ou_1001", null, null))
                .withMessage("code must not be blank");
    }
}