package cn.tolim.brainid.authentication.mfa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.List;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import cn.tolim.brainid.core.authn.mfa.OneTimeCodes;
import cn.tolim.brainid.core.authn.mfa.VerificationCodePolicy;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.authentication.mfa.domain.MfaFactor;
import cn.tolim.brainid.authentication.mfa.error.MfaVerificationException;
import cn.tolim.brainid.authentication.mfa.service.RecoveryCodeService;
import cn.tolim.brainid.authentication.mfa.service.StepUpChallengeService;
import cn.tolim.brainid.authentication.mfa.totp.TotpEnrollmentView;
import cn.tolim.brainid.authentication.mfa.totp.TotpMfaService;
import cn.tolim.brainid.authentication.mfa.totp.TotpSettings;
import cn.tolim.brainid.communal.test.cache.InMemoryCache;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

class SensitiveDataLoggingTest extends MfaPostgresTestSupport {

    private static final VerificationCodePolicy POLICY = new VerificationCodePolicy(6, Duration.ofMinutes(10));
    private static final TotpSettings TOTP_SETTINGS = new TotpSettings("BrainID", 1, 5);

    private final Logger moduleLogger = (Logger) LoggerFactory.getLogger("cn.tolim.brainid.authentication.mfa");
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
    void emitsNoLogEventsAndNoCodesInErrorsWhileHandlingCodes() {
        long accountId = createAccount("alice");
        RecoveryCodeService recoveryCodesService = new RecoveryCodeService(
                recoveryCodes, crypto().randomTokens(), crypto().digests(), Clock.systemUTC());

        List<String> codes = recoveryCodesService.generate(accountId, 5);
        recoveryCodesService.consume(accountId, codes.getFirst());
        recoveryCodesService.consume(accountId, "wrong-recovery-code");
        recoveryCodesService.remaining(accountId);

        StepUpChallengeService stepUp =
                new StepUpChallengeService(new OneTimeCodes(new InMemoryCache(), crypto(), POLICY));
        String stepUpCode = stepUp.issue(accountId);
        String wrongStepUpCode = wrongCode(stepUpCode);
        assertThat(stepUp.verify(accountId, wrongStepUpCode)).isFalse();

        String nextStepUpCode = stepUp.issue(accountId);
        String nextWrongStepUpCode = wrongCode(nextStepUpCode);
        assertThatExceptionOfType(MfaVerificationException.class)
                .isThrownBy(() -> stepUp.requireVerified(accountId, MfaFactor.EMAIL_CODE, nextWrongStepUpCode))
                .satisfies(exception -> assertThat(exception.getMessage())
                        .doesNotContain(codes.getFirst(), stepUpCode, nextStepUpCode, nextWrongStepUpCode));

        assertThat(appender.list).isEmpty();
    }

    @Test
    void keepsTotpSecretsOutOfLogsToStringAndErrorMessages() {
        long accountId = createAccount("alice");
        TotpMfaService totp = new TotpMfaService(
                mfaCredentials, crypto().totp(), Clock.fixed(NOW, ZoneOffset.UTC), TOTP_SETTINGS);

        TotpEnrollmentView enrollment = totp.enroll(accountId, "alice", "phone");
        assertThat(enrollment.toString())
                .doesNotContain(enrollment.secretBase32(), enrollment.otpauthUri());
        assertThat(totp.verify(accountId, "12345")).isFalse();

        assertThatExceptionOfType(ConflictException.class)
                .isThrownBy(() -> totp.enroll(accountId, "alice", "phone"))
                .satisfies(exception -> assertThat(exception.getMessage())
                        .doesNotContain(enrollment.secretBase32(), enrollment.otpauthUri()));

        assertThat(appender.list).isEmpty();
    }

    private static String wrongCode(String code) {
        char last = code.charAt(code.length() - 1);
        return code.substring(0, code.length() - 1) + (last == '0' ? '1' : '0');
    }
}