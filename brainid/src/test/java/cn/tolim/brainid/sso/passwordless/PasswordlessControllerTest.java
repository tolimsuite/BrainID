package cn.tolim.brainid.sso.passwordless;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthJwt;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.sso.interactive.SignViews;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PasswordlessControllerTest {

    private final MagicLinkService magicLinkService = mock(MagicLinkService.class);
    private final EmailOtpService emailOtpService = mock(EmailOtpService.class);
    private final AuthTokenService authTokenService = mock(AuthTokenService.class);
    private final ApplicationConfig applicationConfig = mock(ApplicationConfig.class);
    private final PasswordlessController controller = new PasswordlessController(
            magicLinkService, emailOtpService, authTokenService, applicationConfig,
            "http://localhost:4202");

    @BeforeEach
    void setUp() {
        when(applicationConfig.getFrontendUri()).thenReturn("http://localhost:4200");
        when(magicLinkService.consume(anyString(), anyString()))
                .thenReturn(authentication(0));
    }

    @Test
    void redirectsToTheUcWhenNoRedirectIsRequested() throws IOException {
        MockHttpServletResponse response = consume(null);

        assertThat(response.getRedirectedUrl()).isEqualTo("http://localhost:4202");
    }

    @Test
    void honorsARelativeRedirectTarget() throws IOException {
        MockHttpServletResponse response = consume("/uc/profile");

        assertThat(response.getRedirectedUrl()).isEqualTo("/uc/profile");
    }

    @Test
    void refusesAnAbsoluteRedirectTarget() throws IOException {
        MockHttpServletResponse response = consume("https://evil.example/phish");

        assertThat(response.getRedirectedUrl()).isEqualTo("http://localhost:4202");
    }

    @Test
    void refusesAProtocolRelativeRedirectTarget() throws IOException {
        MockHttpServletResponse response = consume("//evil.example/phish");

        assertThat(response.getRedirectedUrl()).isEqualTo("http://localhost:4202");
    }

    @Test
    void sendsTheGenericMagicLinkAnswer() {
        MockHttpServletRequest request = new MockHttpServletRequest();

        SignViews.Envelope<Void> result = controller.sendMagicLink(
                new PasswordlessViews.AccountRequest("alice@example.test"), request);

        assertThat(result.code()).isZero();
        assertThat(result.message()).isEqualTo(MagicLinkService.ACCEPTED_MESSAGE);
        assertThat(result.data()).isNull();
    }

    @Test
    void sendsTheGenericEmailOtpAnswer() {
        MockHttpServletRequest request = new MockHttpServletRequest();

        SignViews.Envelope<Void> result = controller.sendEmailOtp(
                new PasswordlessViews.AccountRequest("alice@example.test"), request);

        assertThat(result.code()).isZero();
        assertThat(result.message()).isEqualTo(EmailOtpService.ACCEPTED_MESSAGE);
        assertThat(result.data()).isNull();
    }

    @Test
    void redirectsToTheLoginPageWhenTheLinkAwaitsTheSecondFactor() throws IOException {
        when(magicLinkService.consume(anyString(), anyString()))
                .thenReturn(authentication(1));
        AuthJwt stepUpJwt = authJwt("step-up-jwt");
        when(authTokenService.genAuthJwt(any(Authentication.class)))
                .thenReturn(stepUpJwt);

        MockHttpServletResponse response = consume("/uc/profile");

        assertThat(response.getRedirectedUrl()).startsWith(
                "http://localhost:4200/login/mfa?stepUpToken=step-up-jwt&stepUpTwoFactor=1"
                        + "&redirect=%2Fuc%2Fprofile");
    }

    private static Authentication authentication(int twoFactor) {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        SignPrincipal principal = new SignPrincipal(user);
        principal.setTwoFactor(twoFactor);
        return new UsernamePasswordAuthenticationToken(principal, null, List.of());
    }

    private static AuthJwt authJwt(String token) {
        AuthJwt jwt = mock(AuthJwt.class);
        when(jwt.getToken()).thenReturn(token);
        return jwt;
    }

    private MockHttpServletResponse consume(String redirect) throws IOException {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        controller.consumeMagicLinkGet("token-1", redirect, request, response);

        verify(magicLinkService).consume("token-1", request.getRemoteAddr());
        return response;
    }
}