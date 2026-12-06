package cn.tolim.brainid.sso.passwordless;

import cn.tolim.brainid.communal.authentication.otp.AbstractOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.MailOtpAuthnService;
import cn.tolim.brainid.communal.authentication.otp.ratelimit.OtpRateLimiter;
import cn.tolim.brainid.communal.authentication.provider.impl.NormalAuthenticationProvider;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.sso.interactive.SignViews;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class EmailOtpServiceTest {

    private static final String EMAIL = "alice@example.test";

    private final NormalAuthenticationProvider authenticationProvider =
            mock(NormalAuthenticationProvider.class);
    private final MailOtpAuthnService mailOtpAuthnService = mock(MailOtpAuthnService.class);
    private final PasswordlessSessionService sessionService =
            mock(PasswordlessSessionService.class);
    private final AbstractOtpAuthn otpAuthn = mock(AbstractOtpAuthn.class);
    private final FakeRateLimiter rateLimiter = new FakeRateLimiter();
    private final EmailOtpService service = new EmailOtpService(
            authenticationProvider, mailOtpAuthnService, sessionService, rateLimiter);

    @Test
    void sendsACodeThroughTheInstitutionMailSenderForAKnownAccount() {
        UserInfo user = PasswordlessSessionServiceTest.activeUser();
        when(authenticationProvider.loadUserInfo(EMAIL, "")).thenReturn(user);
        when(mailOtpAuthnService.getMailOtpAuthn("inst-1")).thenReturn(otpAuthn);
        when(otpAuthn.produce(user)).thenReturn(true);

        service.send(EMAIL, "203.0.113.7");

        verify(otpAuthn).produce(user);
    }

    @Test
    void answersGenericSuccessWithoutSendingForAnUnknownAccount() {
        service.send("unknown@example.test", "203.0.113.7");

        verifyNoInteractions(mailOtpAuthnService);
    }

    @Test
    void keepsTheGenericAnswerWhenDeliveryFails() {
        UserInfo user = PasswordlessSessionServiceTest.activeUser();
        when(authenticationProvider.loadUserInfo(EMAIL, "")).thenReturn(user);
        when(mailOtpAuthnService.getMailOtpAuthn("inst-1"))
                .thenThrow(new IllegalStateException("smtp down"));

        service.send(EMAIL, "203.0.113.7");

        verify(mailOtpAuthnService).getMailOtpAuthn("inst-1");
    }

    @Test
    void rejectsASecondSendWithinSixtySeconds() {
        rateLimiter.deny("passwordless_email_otp_send");

        assertThatThrownBy(() -> service.send(EMAIL, "203.0.113.7"))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Please wait");
        verifyNoInteractions(authenticationProvider);
    }

    @Test
    void verifiesTheCodeOnceAndReturnsTheSessionToken() {
        UserInfo user = PasswordlessSessionServiceTest.activeUser();
        when(authenticationProvider.loadUserInfo(EMAIL, "")).thenReturn(user);
        when(mailOtpAuthnService.getMailOtpAuthn("inst-1")).thenReturn(otpAuthn);
        when(otpAuthn.validate(any(UserInfo.class), eq("123456"))).thenReturn(true);
        SignViews.Token view = new SignViews.Token(0, "ticket", "Bearer", "access",
                "refresh", 60, null, "user-1", "alice", "alice", "Alice",
                "alice@example.test", "inst-1", "BrainID", 0, List.of(), "org-1", "Org");
        when(sessionService.establishAndView(user)).thenReturn(view);

        SignViews.Token result = service.verify(EMAIL, "123456");

        assertThat(result).isSameAs(view);
        assertThat(rateLimiter.resets()).contains("passwordless_email_otp_verify:" + EMAIL);
    }

    @Test
    void rejectsAnInvalidCodeWithoutEstablishingASession() {
        UserInfo user = PasswordlessSessionServiceTest.activeUser();
        when(authenticationProvider.loadUserInfo(EMAIL, "")).thenReturn(user);
        when(mailOtpAuthnService.getMailOtpAuthn("inst-1")).thenReturn(otpAuthn);
        when(otpAuthn.validate(any(UserInfo.class), eq("000000"))).thenReturn(false);

        assertThatThrownBy(() -> service.verify(EMAIL, "000000"))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("invalid");
        verifyNoInteractions(sessionService);
    }

    @Test
    void rejectsACodeForAnUnknownAccount() {
        assertThatThrownBy(() -> service.verify("unknown@example.test", "123456"))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("invalid");
        verifyNoInteractions(mailOtpAuthnService, sessionService);
    }

    @Test
    void rejectsAttemptsOverTheVerificationRateLimit() {
        rateLimiter.deny("passwordless_email_otp_verify");

        assertThatThrownBy(() -> service.verify(EMAIL, "123456"))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Too many");
        verifyNoInteractions(authenticationProvider);
    }

    private static final class FakeRateLimiter implements OtpRateLimiter {

        private final Set<String> denied = new HashSet<>();
        private final List<String> resets = new ArrayList<>();

        void deny(String scope) {
            denied.add(scope);
        }

        List<String> resets() {
            return List.copyOf(resets);
        }

        @Override
        public boolean tryAcquire(String scope, String key, int maxAttempts, int windowSeconds) {
            return !denied.contains(scope);
        }

        @Override
        public void reset(String scope, String key) {
            resets.add(scope + ":" + key);
        }
    }
}