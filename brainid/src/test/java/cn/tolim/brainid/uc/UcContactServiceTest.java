package cn.tolim.brainid.uc;

import cn.tolim.brainid.communal.authentication.otp.ratelimit.OtpRateLimiter;
import cn.tolim.brainid.communal.authentication.otp.sms.SmsOtpAuthnService;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.lifecycle.VerificationChannel;
import cn.tolim.brainid.lifecycle.VerificationCodeService;
import cn.tolim.brainid.lifecycle.VerificationDeliveryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UcContactServiceTest {

    private static final String USER_ID = "user-1";
    private static final String INST_ID = "inst-1";
    private static final Instant EXPIRES = Instant.parse("2026-01-05T09:05:00Z");

    private final UserInfoService userInfoService = mock(UserInfoService.class);
    private final VerificationCodeService verificationCodeService =
            mock(VerificationCodeService.class);
    private final VerificationDeliveryService deliveryService =
            mock(VerificationDeliveryService.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final OtpRateLimiter otpRateLimiter = mock(OtpRateLimiter.class);
    private final SmsOtpAuthnService smsOtpAuthnService = mock(SmsOtpAuthnService.class);
    private final UcContactService service = new UcContactService(userInfoService,
            verificationCodeService, deliveryService, passwordEncoder, otpRateLimiter,
            smsOtpAuthnService);

    @BeforeEach
    void allowReauthentication() {
        when(otpRateLimiter.tryAcquire(anyString(), anyString(), anyInt(), anyInt()))
                .thenReturn(true);
    }

    @Test
    void sendsTheCodeToTheNormalizedEmailAddress() {
        UserInfo user = user("alice@old.example");
        when(userInfoService.get(USER_ID)).thenReturn(user);
        when(passwordEncoder.matches("secret", "encoded-secret")).thenReturn(true);
        when(verificationCodeService.issueChange(INST_ID, USER_ID, VerificationChannel.EMAIL,
                "alice@new.example"))
                .thenReturn(new VerificationCodeService.IssuedCode("123456", EXPIRES));

        UcViews.ContactChallenge challenge = service.sendEmailCode(user,
                new UcViews.EmailChange("  Alice@New.Example ", "secret"));

        assertThat(challenge.destination()).isEqualTo("alice@new.example");
        assertThat(challenge.expires()).isEqualTo(EXPIRES);
        verify(deliveryService).sendEmail("alice", "alice@new.example", "123456");
    }

    @Test
    void rejectsAnEmailAddressThatIsNotValid() {
        UserInfo user = user("alice@old.example");
        when(userInfoService.get(USER_ID)).thenReturn(user);
        when(passwordEncoder.matches("secret", "encoded-secret")).thenReturn(true);

        assertThatThrownBy(() -> service.sendEmailCode(user,
                new UcViews.EmailChange("not-an-email", "secret")))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("not valid");
        verify(verificationCodeService, never()).issueChange(any(), any(), any(), any());
    }

    @Test
    void rejectsTheEmailAddressTheAccountAlreadyUses() {
        UserInfo user = user("alice@old.example");
        when(userInfoService.get(USER_ID)).thenReturn(user);
        when(passwordEncoder.matches("secret", "encoded-secret")).thenReturn(true);

        assertThatThrownBy(() -> service.sendEmailCode(user,
                new UcViews.EmailChange("ALICE@old.example", "secret")))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("already set");
    }

    @Test
    void rejectsAnEmailAddressOwnedByAnotherAccount() {
        UserInfo user = user("alice@old.example");
        UserInfo owner = user("bob@new.example");
        owner.setId("user-2");
        when(userInfoService.get(USER_ID)).thenReturn(user);
        when(passwordEncoder.matches("secret", "encoded-secret")).thenReturn(true);
        when(userInfoService.findByEmailMobileAndInstId("bob@new.example", INST_ID))
                .thenReturn(owner);

        assertThatThrownBy(() -> service.sendEmailCode(user,
                new UcViews.EmailChange("bob@new.example", "secret")))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("another account");
        verify(deliveryService, never()).sendEmail(any(), any(), any());
    }

    @Test
    void checksThePasswordBeforeRevealingWhetherTheDestinationIsTaken() {
        UserInfo user = user("alice@old.example");
        when(userInfoService.get(USER_ID)).thenReturn(user);
        when(passwordEncoder.matches("wrong", "encoded-secret")).thenReturn(false);

        assertThatThrownBy(() -> service.sendEmailCode(user,
                new UcViews.EmailChange("bob@new.example", "wrong")))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("current password is incorrect");
        verify(userInfoService, never()).findByEmailMobileAndInstId(any(), any());
    }

    @Test
    void rejectsReauthenticationAfterFiveFailures() {
        UserInfo user = user("alice@old.example");
        when(userInfoService.get(USER_ID)).thenReturn(user);
        when(otpRateLimiter.tryAcquire("uc_contact_change_reauth", USER_ID, 5, 300))
                .thenReturn(false);

        assertThatThrownBy(() -> service.sendEmailCode(user,
                new UcViews.EmailChange("alice@new.example", "secret")))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Too many password verification attempts");
    }

    @Test
    void confirmStoresTheEmailOfTheVerifiedDestination() {
        UserInfo user = user("alice@old.example");
        UserInfo updated = user("alice@new.example");
        updated.setEmailVerified(1);
        when(userInfoService.get(USER_ID)).thenReturn(user, updated);
        when(passwordEncoder.matches("secret", "encoded-secret")).thenReturn(true);
        when(userInfoService.updateEmail(any(UserInfo.class))).thenReturn(true);

        UcViews.Profile profile = service.confirmEmail(user,
                new UcViews.EmailChangeConfirm("alice@new.example", "123456", "secret"));

        ArgumentCaptor<UserInfo> stored = ArgumentCaptor.forClass(UserInfo.class);
        verify(verificationCodeService).verifyChange(USER_ID, VerificationChannel.EMAIL,
                "alice@new.example", "123456");
        verify(userInfoService).updateEmail(stored.capture());
        assertThat(stored.getValue().getId()).isEqualTo(USER_ID);
        assertThat(stored.getValue().getEmail()).isEqualTo("alice@new.example");
        assertThat(stored.getValue().getEmailVerified()).isEqualTo(1);
        assertThat(profile.email()).isEqualTo("alice@new.example");
        assertThat(profile.emailVerified()).isTrue();
    }

    @Test
    void confirmDoesNotStoreTheEmailWhenTheCodeDoesNotMatchTheDestination() {
        UserInfo user = user("alice@old.example");
        when(userInfoService.get(USER_ID)).thenReturn(user);
        when(passwordEncoder.matches("secret", "encoded-secret")).thenReturn(true);
        doThrow(new ValidationException("VERIFICATION_CODE_INVALID",
                "The verification code is invalid"))
                .when(verificationCodeService)
                .verifyChange(USER_ID, VerificationChannel.EMAIL, "alice@new.example", "999999");

        assertThatThrownBy(() -> service.confirmEmail(user,
                new UcViews.EmailChangeConfirm("alice@new.example", "999999", "secret")))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("verification code is invalid");
        verify(userInfoService, never()).updateEmail(any());
    }

    @Test
    void sendsTheCodeToTheTrimmedMobileNumber() {
        UserInfo user = user("alice@old.example");
        user.setMobile("+8613000000000");
        when(userInfoService.get(USER_ID)).thenReturn(user);
        when(passwordEncoder.matches("secret", "encoded-secret")).thenReturn(true);
        when(verificationCodeService.issueChange(INST_ID, USER_ID, VerificationChannel.MOBILE,
                "+8613800000000"))
                .thenReturn(new VerificationCodeService.IssuedCode("654321", EXPIRES));

        UcViews.ContactChallenge challenge = service.sendMobileCode(user,
                new UcViews.MobileChange(" +8613800000000 ", "secret"));

        assertThat(challenge.destination()).isEqualTo("+8613800000000");
        verify(deliveryService).sendMobile(INST_ID, "+8613800000000", "654321");
    }

    @Test
    void rejectsAMobileNumberThatIsNotValid() {
        UserInfo user = user("alice@old.example");
        when(userInfoService.get(USER_ID)).thenReturn(user);
        when(passwordEncoder.matches("secret", "encoded-secret")).thenReturn(true);

        assertThatThrownBy(() -> service.sendMobileCode(user,
                new UcViews.MobileChange("+86 138 0000 0000", "secret")))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("mobile number is not valid");
    }

    @Test
    void confirmStoresTheMobileNumberOfTheVerifiedDestination() {
        UserInfo user = user("alice@old.example");
        UserInfo updated = user("alice@old.example");
        updated.setMobile("+8613800000000");
        updated.setMobileVerified(1);
        when(userInfoService.get(USER_ID)).thenReturn(user, updated);
        when(passwordEncoder.matches("secret", "encoded-secret")).thenReturn(true);
        when(userInfoService.updateMobile(any(UserInfo.class))).thenReturn(true);

        UcViews.Profile profile = service.confirmMobile(user,
                new UcViews.MobileChangeConfirm("+8613800000000", "123456", "secret"));

        verify(verificationCodeService).verifyChange(USER_ID, VerificationChannel.MOBILE,
                "+8613800000000", "123456");
        assertThat(profile.mobile()).isEqualTo("+8613800000000");
        assertThat(profile.mobileVerified()).isTrue();
    }

    private static UserInfo user(String email) {
        UserInfo user = new UserInfo();
        user.setId(USER_ID);
        user.setInstId(INST_ID);
        user.setUsername("alice");
        user.setEmail(email);
        user.setPassword("encoded-secret");
        return user;
    }
}