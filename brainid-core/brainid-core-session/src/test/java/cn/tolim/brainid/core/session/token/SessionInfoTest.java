package cn.tolim.brainid.core.session.token;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import org.junit.jupiter.api.Test;

class SessionInfoTest {

    @Test
    void keepsFields() {
        SessionInfo info = new SessionInfo("user-1", "login", "satoken", "token-value", 100L, 200L, 50L);

        assertThat(info.loginId()).isEqualTo("user-1");
        assertThat(info.loginType()).isEqualTo("login");
        assertThat(info.tokenName()).isEqualTo("satoken");
        assertThat(info.tokenValue()).isEqualTo("token-value");
        assertThat(info.tokenTimeout()).isEqualTo(100L);
        assertThat(info.sessionTimeout()).isEqualTo(200L);
        assertThat(info.tokenActiveTimeout()).isEqualTo(50L);
    }

    @Test
    void rejectsBlankTextFields() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new SessionInfo(" ", "login", "satoken", "token", 0L, 0L, 0L))
                .withMessage("loginId must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new SessionInfo("user-1", "login", " ", "token", 0L, 0L, 0L))
                .withMessage("tokenName must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new SessionInfo("user-1", "login", "satoken", " ", 0L, 0L, 0L))
                .withMessage("tokenValue must not be blank");
    }

    @Test
    void rejectsNullLoginType() {
        assertThatNullPointerException()
                .isThrownBy(() -> new SessionInfo("user-1", null, "satoken", "token", 0L, 0L, 0L))
                .withMessage("loginType must not be null");
    }
}