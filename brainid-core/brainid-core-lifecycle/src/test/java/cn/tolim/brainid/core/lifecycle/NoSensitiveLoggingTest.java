package cn.tolim.brainid.core.lifecycle;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import cn.tolim.brainid.core.lifecycle.domain.IssuedToken;
import cn.tolim.brainid.core.lifecycle.domain.TokenPurpose;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

class NoSensitiveLoggingTest extends LifecyclePostgresTestSupport {

    private final Logger moduleLogger = (Logger) LoggerFactory.getLogger("cn.tolim.brainid.core.lifecycle");
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();

    @BeforeEach
    void attachAppender() {
        appender.start();
        moduleLogger.addAppender(appender);
    }

    @AfterEach
    void detachAppender() {
        moduleLogger.detachAppender(appender);
        appender.stop();
    }

    @Test
    void emitsNoLogEventsWhileHandlingTokensAndPasswords() {
        long accountId = createAccountWithPassword("alice", PASSWORD);
        String hashedLoginKey = crypto().digests().sha256Hex("alice");

        IssuedToken resetToken = service.requestPasswordReset(accountId, TTL);
        service.resetPassword(resetToken.rawToken(), NEW_PASSWORD);
        IssuedToken invitation = service.invite(accountId, "alice@example.com", TTL);
        service.acceptInvitation(invitation.rawToken(), "invited password value");
        IssuedToken verification = service.issueVerification(accountId, TokenPurpose.VERIFY_EMAIL, TTL);
        service.verify(verification.rawToken(), TokenPurpose.VERIFY_EMAIL);
        service.changePassword(accountId, "invited password value", "changed password value");
        service.adminResetPassword(accountId, "administrator password");
        loginAttemptGuard.recordFailure(hashedLoginKey);
        service.clearLockout("alice");
        service.passwordExpired(accountId, clock.instant());

        assertThat(appender.list).isEmpty();
    }
}