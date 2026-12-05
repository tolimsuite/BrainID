package cn.tolim.brainid.sso.uc;

import cn.tolim.brainid.communal.authentication.otp.algorithm.OtpKeyUriFormat;
import cn.tolim.brainid.communal.authentication.otp.impl.TimeBasedOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.ratelimit.OtpRateLimiter;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class UcMfaControllerTest {

    private static final String PENDING_ATTRIBUTE = "brainid.uc.mfa.pending-secret";

    private final UserInfoService userInfoService = mock(UserInfoService.class);
    private final OtpKeyUriFormat otpKeyUriFormat = mock(OtpKeyUriFormat.class);
    private final TimeBasedOtpAuthn timeBasedOtpAuthn = mock(TimeBasedOtpAuthn.class);
    private final PasswordReciprocal passwordReciprocal = mock(PasswordReciprocal.class);
    private final OtpRateLimiter otpRateLimiter = mock(OtpRateLimiter.class);
    private final UcMfaController controller = new UcMfaController(
            userInfoService, otpKeyUriFormat, timeBasedOtpAuthn,
            passwordReciprocal, otpRateLimiter);

    @Test
    void generatedSecretIsRequiredForBinding() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        when(otpKeyUriFormat.getType()).thenReturn("totp");
        when(otpKeyUriFormat.getIssuer()).thenReturn("BrainID");
        when(otpKeyUriFormat.getDomain()).thenReturn("tolim.cn");
        when(otpKeyUriFormat.getDigits()).thenReturn(6);
        when(otpKeyUriFormat.getPeriod()).thenReturn(30);

        UcViews.MfaSetup setup = controller.generate(request, user(1));

        assertThat(setup.secret()).isNotBlank();
        assertThat(setup.otpauthUri()).startsWith("otpauth://");
        assertThat(request.getSession(false).getAttribute(PENDING_ATTRIBUTE))
                .isEqualTo(setup.secret());

        assertThatThrownBy(() -> controller.bind(
                new UcViews.MfaBind("another-secret", "123456"), request, user(1)))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("does not match");
    }

    @Test
    void bindsTheGeneratedSecretAfterCodeVerification() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(PENDING_ATTRIBUTE, "MOCKSECRET");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(session);
        when(otpRateLimiter.tryAcquire(anyString(), anyString(), anyInt(), anyInt()))
                .thenReturn(true);
        when(passwordReciprocal.encode("MOCKSECRET")).thenReturn("encoded");
        when(timeBasedOtpAuthn.validate("encoded", "123456")).thenReturn(true);
        when(userInfoService.updateSharedSecret(any(UserInfo.class))).thenReturn(true);

        controller.bind(new UcViews.MfaBind("MOCKSECRET", "123456"), request, user(1));

        assertThat(session.getAttribute(PENDING_ATTRIBUTE)).isNull();
    }

    private static UserInfo user(int status) {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        user.setStatus(status);
        return user;
    }
}
