package cn.tolim.brainid.core.session.login;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.context.mock.SaTokenContextMockUtil;
import cn.dev33.satoken.dao.SaTokenDaoDefaultImpl;
import cn.dev33.satoken.stp.StpUtil;
import cn.tolim.brainid.communal.core.error.UnauthorizedException;
import cn.tolim.brainid.core.session.error.SessionErrorCodes;
import cn.tolim.brainid.core.session.token.SessionInfo;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LoginSessionsTest {

    private final LoginSessions sessions = new LoginSessions();

    @BeforeEach
    void setUp() {
        SaTokenContextMockUtil.setMockContext();
        SaManager.setSaTokenDao(new SaTokenDaoDefaultImpl());
    }

    @AfterEach
    void tearDown() {
        SaTokenContextMockUtil.clearContext();
    }

    @Test
    void loginCreatesCurrentSession() {
        sessions.login("user-1");

        SessionInfo info = sessions.require();

        assertThat(info.loginId()).isEqualTo("user-1");
        assertThat(info.loginType()).isEqualTo("login");
        assertThat(info.tokenName()).isEqualTo("satoken");
        assertThat(info.tokenValue()).isNotBlank();
        assertThat(sessions.requireLoginId()).isEqualTo("user-1");
    }

    @Test
    void currentIsEmptyWithoutLogin() {
        assertThat(sessions.isLoggedIn()).isFalse();
        assertThat(sessions.current()).isEmpty();
        assertThat(sessions.currentTokenValue()).isEmpty();
    }

    @Test
    void requireFailsWithoutLogin() {
        assertThatExceptionOfType(UnauthorizedException.class)
                .isThrownBy(sessions::require)
                .satisfies(exception -> {
                    assertThat(exception.getCode()).isEqualTo(SessionErrorCodes.LOGIN_REQUIRED);
                    assertThat(exception.getMessage()).isEqualTo("login required");
                });
    }

    @Test
    void requireLoginIdFailsWithoutLogin() {
        assertThatExceptionOfType(UnauthorizedException.class)
                .isThrownBy(sessions::requireLoginId)
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(SessionErrorCodes.LOGIN_REQUIRED));
    }

    @Test
    void currentTokenValueMatchesCurrentSession() {
        sessions.login("user-1");

        String tokenValue = sessions.currentTokenValue().orElseThrow();

        assertThat(tokenValue).isNotBlank();
        assertThat(tokenValue).isEqualTo(StpUtil.getTokenValueNotCut());
        assertThat(tokenValue).isEqualTo(sessions.require().tokenValue());
    }

    @Test
    void logoutClearsCurrentSession() {
        sessions.login("user-1");

        sessions.logout();

        assertThat(sessions.isLoggedIn()).isFalse();
        assertThat(sessions.current()).isEmpty();
        assertThat(sessions.currentTokenValue()).isEmpty();
    }

    @Test
    void logoutAllInvalidatesTheAccount() {
        sessions.login("user-1");

        sessions.logoutAll("user-1");

        assertThat(sessions.isLoggedIn()).isFalse();
        assertThat(sessions.isLoggedIn("user-1")).isFalse();
    }

    @Test
    void kickoutInvalidatesTheAccount() {
        sessions.login("user-1");

        sessions.kickout("user-1");

        assertThat(sessions.isLoggedIn()).isFalse();
        assertThat(sessions.isLoggedIn("user-1")).isFalse();
    }

    @Test
    void isLoggedInReportsExistingAccountSessions() {
        sessions.login("user-1");

        assertThat(sessions.isLoggedIn("user-1")).isTrue();
        assertThat(sessions.isLoggedIn("user-2")).isFalse();

        sessions.logout();

        assertThat(sessions.isLoggedIn("user-1")).isFalse();
    }

    @Test
    void loginSwitchesCurrentSessionAndKeepsOtherAccountSession() {
        sessions.login("user-1");
        String firstToken = sessions.currentTokenValue().orElseThrow();

        sessions.login("user-2");
        String secondToken = sessions.currentTokenValue().orElseThrow();

        assertThat(secondToken).isNotEqualTo(firstToken);
        assertThat(sessions.requireLoginId()).isEqualTo("user-2");
        assertThat(sessions.isLoggedIn("user-1")).isTrue();
        assertThat(sessions.isLoggedIn("user-2")).isTrue();
    }

    @Test
    void logoutAllLeavesOtherAccountsUntouched() {
        sessions.login("user-1");
        sessions.login("user-2");

        sessions.logoutAll("user-1");

        assertThat(sessions.isLoggedIn("user-1")).isFalse();
        assertThat(sessions.isLoggedIn("user-2")).isTrue();
        assertThat(sessions.requireLoginId()).isEqualTo("user-2");
    }

    @Test
    void kickoutLeavesOtherAccountsUntouched() {
        sessions.login("user-1");
        sessions.login("user-2");

        sessions.kickout("user-1");

        assertThat(sessions.isLoggedIn("user-1")).isFalse();
        assertThat(sessions.isLoggedIn("user-2")).isTrue();
        assertThat(sessions.requireLoginId()).isEqualTo("user-2");
    }

    @Test
    void kickoutOfUnknownAccountDoesNothing() {
        sessions.kickout("user-1");
        sessions.logoutAll("user-1");

        assertThat(sessions.isLoggedIn()).isFalse();
        assertThat(sessions.isLoggedIn("user-1")).isFalse();
    }

    @Test
    void loginAfterKickoutCreatesFreshToken() {
        sessions.login("user-1");
        String firstToken = sessions.currentTokenValue().orElseThrow();

        sessions.kickout("user-1");
        sessions.login("user-1");

        assertThat(sessions.isLoggedIn("user-1")).isTrue();
        assertThat(sessions.currentTokenValue().orElseThrow()).isNotEqualTo(firstToken);
    }

    @Test
    void rejectsBlankLoginId() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> sessions.login(" "))
                .withMessage("loginId must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> sessions.logoutAll(" "))
                .withMessage("loginId must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> sessions.kickout(" "))
                .withMessage("loginId must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> sessions.isLoggedIn(" "))
                .withMessage("loginId must not be blank");
    }

    @Test
    void rejectsNullLoginId() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> sessions.login(null))
                .withMessage("loginId must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> sessions.logoutAll(null))
                .withMessage("loginId must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> sessions.kickout(null))
                .withMessage("loginId must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> sessions.isLoggedIn(null))
                .withMessage("loginId must not be blank");
    }

    @Test
    void tokenByLoginIdMatchesCurrentToken() {
        sessions.login("user-1");

        String tokenValue = sessions.tokenByLoginId("user-1").orElseThrow();

        assertThat(tokenValue).isEqualTo(sessions.currentTokenValue().orElseThrow());
    }

    @Test
    void tokenByLoginIdIsEmptyWithoutSession() {
        assertThat(sessions.tokenByLoginId("user-1")).isEmpty();
    }

    @Test
    void revokeTokenInvalidatesTheSession() {
        sessions.login("user-1");
        String tokenValue = sessions.currentTokenValue().orElseThrow();

        sessions.revokeToken(tokenValue);

        assertThat(sessions.isLoggedIn()).isFalse();
        assertThat(sessions.isLoggedIn("user-1")).isFalse();
    }

    @Test
    void kickoutTokenInvalidatesTheSession() {
        sessions.login("user-1");
        String tokenValue = sessions.currentTokenValue().orElseThrow();

        sessions.kickoutToken(tokenValue);

        assertThat(sessions.isLoggedIn()).isFalse();
    }

    @Test
    void rejectsBlankTokenValue() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> sessions.revokeToken(" "))
                .withMessage("tokenValue must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> sessions.kickoutToken(" "))
                .withMessage("tokenValue must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> sessions.revokeToken(null))
                .withMessage("tokenValue must not be blank");
    }
}