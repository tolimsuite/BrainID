package cn.tolim.brainid.sso.uc;

import cn.tolim.brainid.communal.authentication.otp.algorithm.OtpKeyUriFormat;
import cn.tolim.brainid.communal.authentication.otp.impl.HotpOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.impl.TimeBasedOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.ratelimit.OtpRateLimiter;
import cn.tolim.brainid.communal.core.constant.auth.ConstsTwoFactor;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.recovery.RecoveryCodeService;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class UcMfaServiceTest {

    private static final String USER_ID = "user-1";

    private final UserInfoService userInfoService = mock(UserInfoService.class);
    private final OtpKeyUriFormat otpKeyUriFormat =
            new OtpKeyUriFormat("totp", "BrainID", "tolim.cn", 6, 30);
    private final TimeBasedOtpAuthn timeBasedOtpAuthn = mock(TimeBasedOtpAuthn.class);
    private final HotpOtpAuthn hotpOtpAuthn = mock(HotpOtpAuthn.class);
    private final PasswordReciprocal passwordReciprocal = mock(PasswordReciprocal.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final OtpRateLimiter otpRateLimiter = mock(OtpRateLimiter.class);
    private final RecoveryCodeService recoveryCodeService = mock(RecoveryCodeService.class);
    private final UcMfaService service = new UcMfaService(
            userInfoService, otpKeyUriFormat, timeBasedOtpAuthn, hotpOtpAuthn,
            passwordReciprocal, passwordEncoder, otpRateLimiter, recoveryCodeService);

    @Test
    void statusReportsTotpWhenTheStoredSecretHasNoCounter() {
        UserInfo stored = storedUser("encoded-secret", null, ConstsTwoFactor.NONE);
        when(userInfoService.get(USER_ID)).thenReturn(stored);
        when(recoveryCodeService.remaining(USER_ID)).thenReturn(4);

        UcViews.MfaStatus status = service.status(user());

        assertThat(status.totpEnabled()).isTrue();
        assertThat(status.hotpEnabled()).isFalse();
        assertThat(status.recoveryRemaining()).isEqualTo(4);
        assertThat(status.digits()).isEqualTo(6);
        assertThat(status.period()).isEqualTo(30);
        assertThat(status.issuer()).isEqualTo("BrainID");
        assertThat(status.supported()).containsExactly("TOTP", "HOTP", "RECOVERY");
    }

    @Test
    void statusReportsHotpWhenACounterIsStored() {
        when(userInfoService.get(USER_ID))
                .thenReturn(storedUser("encoded-secret", "1", ConstsTwoFactor.HOTP));

        UcViews.MfaStatus status = service.status(user());

        assertThat(status.totpEnabled()).isFalse();
        assertThat(status.hotpEnabled()).isTrue();
    }

    @Test
    void statusKeepsTotpForLegacyCounterDefaults() {
        when(userInfoService.get(USER_ID))
                .thenReturn(storedUser("encoded-secret", "0", ConstsTwoFactor.TOTP));

        UcViews.MfaStatus status = service.status(user());

        assertThat(status.totpEnabled()).isTrue();
        assertThat(status.hotpEnabled()).isFalse();
    }

    @Test
    void statusListsTokenCardMethodsOnlyWhenConfigured() {
        when(userInfoService.get(USER_ID))
                .thenReturn(storedUser("encoded-secret", null, ConstsTwoFactor.RSA_OTP));

        assertThat(service.status(user()).supported())
                .containsExactly("TOTP", "HOTP", "RECOVERY", "RSA");

        when(userInfoService.get(USER_ID))
                .thenReturn(storedUser("encoded-secret", null, ConstsTwoFactor.CAP_OTP));

        assertThat(service.status(user()).supported())
                .containsExactly("TOTP", "HOTP", "RECOVERY", "CAP");
    }

    @Test
    void statusFailsWhenTheUserNoLongerExists() {
        when(userInfoService.get(USER_ID)).thenReturn(null);

        assertThatThrownBy(() -> service.status(user()))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining(USER_ID);
    }

    @Test
    void generateHotpReturnsTheFirstCounterAndAnOtpAuthUri() {
        when(userInfoService.get(USER_ID)).thenReturn(storedUser("", null, ConstsTwoFactor.NONE));

        UcViews.MfaHotpSetup setup = service.generateHotp(user());

        assertThat(setup.secret()).isNotBlank();
        assertThat(setup.counter()).isZero();
        assertThat(setup.otpauthUri()).startsWith("otpauth://hotp/")
                .contains("secret=" + setup.secret())
                .endsWith("&counter=0");
    }

    @Test
    void bindHotpPersistsTheEncodedSecretCounterAndType() {
        allowReauthentication(storedUser("encoded-secret", "1", ConstsTwoFactor.HOTP));
        when(otpRateLimiter.tryAcquire(eq("uc_mfa_hotp_bind"), eq(USER_ID),
                anyInt(), anyInt())).thenReturn(true);
        when(passwordReciprocal.encode("HOTPSECRET")).thenReturn("encoded");
        when(hotpOtpAuthn.validate(any(UserInfo.class), eq("858575"))).thenReturn(true);
        when(userInfoService.updateSharedSecret(any(UserInfo.class))).thenReturn(true);
        when(userInfoService.updateAuthnType(any(UserInfo.class))).thenReturn(true);

        service.bindHotp(user(), "HOTPSECRET",
                new UcViews.MfaBind("HOTPSECRET", "858575", "pw"));

        ArgumentCaptor<UserInfo> update = ArgumentCaptor.forClass(UserInfo.class);
        verify(userInfoService).updateSharedSecret(update.capture());
        assertThat(update.getValue().getId()).isEqualTo(USER_ID);
        assertThat(update.getValue().getSharedSecret()).isEqualTo("encoded");
        assertThat(update.getValue().getSharedCounter()).isEqualTo("1");
        ArgumentCaptor<UserInfo> type = ArgumentCaptor.forClass(UserInfo.class);
        verify(userInfoService).updateAuthnType(type.capture());
        assertThat(type.getValue().getAuthnType()).isEqualTo(ConstsTwoFactor.HOTP);
        verify(otpRateLimiter).reset("uc_mfa_hotp_bind", USER_ID);
    }

    @Test
    void bindHotpRequiresReauthentication() {
        UserInfo stored = storedUser("encoded-secret", "1", ConstsTwoFactor.HOTP);
        stored.setPassword("pw-hash");
        when(userInfoService.get(USER_ID)).thenReturn(stored);
        when(passwordEncoder.matches("wrong", "pw-hash")).thenReturn(false);
        when(otpRateLimiter.tryAcquire(anyString(), eq(USER_ID), anyInt(), anyInt()))
                .thenReturn(true);

        assertThatThrownBy(() -> service.bindHotp(user(), "HOTPSECRET",
                new UcViews.MfaBind("HOTPSECRET", "858575", "wrong")))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("current password is incorrect");
        verifyNoInteractions(hotpOtpAuthn);
    }

    @Test
    void bindHotpRejectsMissingPendingSecret() {
        allowReauthentication(storedUser("encoded-secret", "1", ConstsTwoFactor.HOTP));

        assertThatThrownBy(() -> service.bindHotp(user(), "",
                new UcViews.MfaBind("HOTPSECRET", "858575", "pw")))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Generate a new HOTP secret");
        verifyNoInteractions(hotpOtpAuthn);
    }

    @Test
    void bindHotpRejectsMismatchedSecret() {
        allowReauthentication(storedUser("encoded-secret", "1", ConstsTwoFactor.HOTP));

        assertThatThrownBy(() -> service.bindHotp(user(), "PENDING",
                new UcViews.MfaBind("OTHER", "858575", "pw")))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("does not match");
        verifyNoInteractions(hotpOtpAuthn);
    }

    @Test
    void bindHotpRejectsInvalidFirstCode() {
        allowReauthentication(storedUser("encoded-secret", "1", ConstsTwoFactor.HOTP));
        when(otpRateLimiter.tryAcquire(eq("uc_mfa_hotp_bind"), eq(USER_ID),
                anyInt(), anyInt())).thenReturn(true);
        when(passwordReciprocal.encode("HOTPSECRET")).thenReturn("encoded");
        when(hotpOtpAuthn.validate(any(UserInfo.class), eq("000000"))).thenReturn(false);

        assertThatThrownBy(() -> service.bindHotp(user(), "HOTPSECRET",
                new UcViews.MfaBind("HOTPSECRET", "000000", "pw")))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("invalid");
        verify(userInfoService, never()).updateSharedSecret(any(UserInfo.class));
    }

    @Test
    void bindHotpHonoursTheAttemptLimit() {
        allowReauthentication(storedUser("encoded-secret", "1", ConstsTwoFactor.HOTP));
        when(otpRateLimiter.tryAcquire(eq("uc_mfa_hotp_bind"), eq(USER_ID),
                anyInt(), anyInt())).thenReturn(false);

        assertThatThrownBy(() -> service.bindHotp(user(), "HOTPSECRET",
                new UcViews.MfaBind("HOTPSECRET", "858575", "pw")))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Too many verification attempts");
        verifyNoInteractions(hotpOtpAuthn);
    }

    @Test
    void unbindHotpClearsTheSecretAndTheAuthenticationType() {
        allowReauthentication(storedUser("encoded-secret", "3", ConstsTwoFactor.HOTP));
        when(userInfoService.updateSharedSecret(any(UserInfo.class))).thenReturn(true);
        when(userInfoService.updateAuthnType(any(UserInfo.class))).thenReturn(true);

        service.unbindHotp(user(), "pw");

        ArgumentCaptor<UserInfo> update = ArgumentCaptor.forClass(UserInfo.class);
        verify(userInfoService).updateSharedSecret(update.capture());
        assertThat(update.getValue().getSharedSecret()).isEmpty();
        ArgumentCaptor<UserInfo> type = ArgumentCaptor.forClass(UserInfo.class);
        verify(userInfoService).updateAuthnType(type.capture());
        assertThat(type.getValue().getAuthnType()).isEqualTo(ConstsTwoFactor.NONE);
    }

    @Test
    void unbindHotpRejectsUsersWithoutHotpAsActiveMethod() {
        allowReauthentication(storedUser("encoded-secret", null, ConstsTwoFactor.TOTP));

        assertThatThrownBy(() -> service.unbindHotp(user(), "pw"))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("not the active second factor");
        verify(userInfoService, never()).updateSharedSecret(any(UserInfo.class));
    }

    @Test
    void generateRecoveryCodesReturnsTheServiceCodes() {
        when(userInfoService.get(USER_ID)).thenReturn(storedUser("", null, ConstsTwoFactor.NONE));
        when(otpRateLimiter.tryAcquire(anyString(), eq(USER_ID), anyInt(), anyInt()))
                .thenReturn(true);
        when(recoveryCodeService.generate(any(UserInfo.class), eq(10)))
                .thenReturn(List.of("AAAAA-BBBBB"));

        UcViews.RecoveryCodes codes = service.generateRecoveryCodes(user());

        assertThat(codes.codes()).containsExactly("AAAAA-BBBBB");
    }

    @Test
    void generateRecoveryCodesHonoursTheHourlyLimit() {
        when(userInfoService.get(USER_ID)).thenReturn(storedUser("", null, ConstsTwoFactor.NONE));
        when(otpRateLimiter.tryAcquire(anyString(), anyString(), anyInt(), anyInt()))
                .thenReturn(false);

        assertThatThrownBy(() -> service.generateRecoveryCodes(user()))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Too many recovery code requests");
        verifyNoInteractions(recoveryCodeService);
    }

    @Test
    void recoveryStatusReportsRemainingCodes() {
        when(userInfoService.get(USER_ID)).thenReturn(storedUser("", null, ConstsTwoFactor.NONE));
        when(recoveryCodeService.remaining(USER_ID)).thenReturn(7);

        assertThat(service.recoveryStatus(user()).remaining()).isEqualTo(7);
    }

    private void allowReauthentication(UserInfo stored) {
        stored.setPassword("pw-hash");
        when(userInfoService.get(USER_ID)).thenReturn(stored);
        when(passwordEncoder.matches("pw", "pw-hash")).thenReturn(true);
        when(otpRateLimiter.tryAcquire(anyString(), eq(USER_ID), anyInt(), anyInt()))
                .thenReturn(true);
    }

    private static UserInfo user() {
        UserInfo user = new UserInfo();
        user.setId(USER_ID);
        user.setUsername("alice");
        user.setStatus(1);
        return user;
    }

    private static UserInfo storedUser(String sharedSecret, String sharedCounter, int authnType) {
        UserInfo user = new UserInfo();
        user.setId(USER_ID);
        user.setUsername("alice");
        user.setInstId("inst-1");
        user.setSharedSecret(sharedSecret);
        user.setSharedCounter(sharedCounter);
        user.setAuthnType(authnType);
        return user;
    }
}