package cn.tolim.brainid.oauth.interactive;

import cn.tolim.brainid.communal.authentication.core.jwt.AuthJwt;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider.AuthType;
import cn.tolim.brainid.communal.authentication.provider.support.cas.CasTrustLoginService;
import cn.tolim.brainid.communal.authentication.provider.twofactor.TwoFactorAuthenticationProvider;
import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.core.error.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class SignServiceTest {

    private AuthTokenService authTokenService;
    private AbstractAuthenticationProvider authenticationProvider;
    private TwoFactorAuthenticationProvider twoFactorAuthenticationProvider;
    private CasTrustLoginService casTrustLoginService;
    private SignService signService;
    private Authentication authentication;
    private AuthJwt authJwt;

    @BeforeEach
    void setUp() {
        authTokenService = mock(AuthTokenService.class);
        authenticationProvider = mock(AbstractAuthenticationProvider.class);
        twoFactorAuthenticationProvider = mock(TwoFactorAuthenticationProvider.class);
        casTrustLoginService = mock(CasTrustLoginService.class);
        signService = new SignService(
                authTokenService,
                mock(ApplicationConfig.class),
                authenticationProvider,
                twoFactorAuthenticationProvider,
                casTrustLoginService,
                mock(OAuthDtoMapper.class));
        authentication = new UsernamePasswordAuthenticationToken("alice", null);
        authJwt = new AuthJwt(
                "ticket", "Bearer", "access", "refresh", 60, null,
                "id", "name", "alice", "Alice", "alice@example.test",
                "inst", "BrainID", 0, List.of());
    }

    @Test
    void publicSignInRejectsTrustedAuthType() {
        when(authTokenService.validateJwtToken("state")).thenReturn(true);
        when(authenticationProvider.authenticate(any()))
                .thenThrow(new BadCredentialsException("Authentication type is not allowed"));

        SignViews.Envelope<SignViews.Token> result = signService.signIn(
                request("alice", null, AuthType.TRUSTED, null, null, "state"));

        assertThat(result.code()).isEqualTo(2);
        assertThat(result.data()).isNull();
        verify(authenticationProvider, never()).authenticateTrusted(any());
    }

    @Test
    void publicSignInRejectsMissingStateBeforeAuthentication() {
        SignViews.Envelope<SignViews.Token> result = signService.signIn(
                request("alice", "secret", AuthType.NORMAL, null, null, null));

        assertThat(result.code()).isEqualTo(2);
        assertThat(result.message()).isEqualTo("Invalid login state");
        verifyNoInteractions(authenticationProvider);
    }

    @Test
    void publicSignInStillAllowsNormalAuthentication() {
        when(authTokenService.validateJwtToken("state")).thenReturn(true);
        when(authenticationProvider.authenticate(any())).thenReturn(authentication);
        when(authTokenService.genAuthJwt(authentication)).thenReturn(authJwt);

        SignViews.Envelope<SignViews.Token> result = signService.signIn(
                request("alice", "secret", AuthType.NORMAL, null, null, "state"));

        assertThat(result.code()).isZero();
        assertThat(result.data().token()).isEqualTo("access");
        verify(authenticationProvider).authenticate(any());
        verify(authenticationProvider, never()).authenticateTrusted(any());
    }

    @Test
    void publicSignInRejectsPasswordlessNormalAuthentication() {
        when(authTokenService.validateJwtToken("state")).thenReturn(true);
        when(authenticationProvider.authenticate(any()))
                .thenThrow(new BadCredentialsException("Password is required"));

        SignViews.Envelope<SignViews.Token> result = signService.signIn(
                request("alice", "", AuthType.NORMAL, null, null, "state"));

        assertThat(result.code()).isEqualTo(2);
        assertThat(result.data()).isNull();
        verify(authenticationProvider, never()).authenticateTrusted(any());
    }

    @Test
    void mfaDispatchesToTwoFactorProviderInsteadOfTrusted() {
        when(twoFactorAuthenticationProvider.doAuthenticate(any())).thenReturn(authentication);
        when(authTokenService.genAuthJwt(authentication)).thenReturn(authJwt);

        SignViews.Envelope<SignViews.Token> result = signService.completeTwoFactor(
                request("alice", null, null, "two-factor-jwt", "123456", null));

        assertThat(result.code()).isZero();
        assertThat(result.data().token()).isEqualTo("access");
        verify(twoFactorAuthenticationProvider).doAuthenticate(any());
        verify(authenticationProvider, never()).authenticate(any());
        verify(authenticationProvider, never()).authenticateTrusted(any());
    }

    @Test
    void mfaRejectsMissingJwtOrOtpWithoutCallingProvider() {
        SignViews.Envelope<SignViews.Token> result = signService.completeTwoFactor(
                request("admin", null, null, null, null, null));

        assertThat(result.code()).isEqualTo(2);
        assertThat(result.data()).isNull();
        verifyNoInteractions(twoFactorAuthenticationProvider);
    }

    @Test
    void casTrustUsesValidatedServerFlow() {
        when(casTrustLoginService.buildLoginUser("ST-valid")).thenReturn("alice");
        when(authenticationProvider.authenticateTrusted(any())).thenReturn(authentication);
        when(authTokenService.genAuthJwt(authentication)).thenReturn(authJwt);

        SignViews.Envelope<SignViews.Token> result = signService.trust("ST-valid");

        assertThat(result.code()).isZero();
        assertThat(result.data().token()).isEqualTo("access");
        verify(authenticationProvider).authenticateTrusted(any());
        verify(authenticationProvider, never()).authenticate(any());
    }

    @Test
    void invalidCasTicketDoesNotAuthenticate() {
        when(casTrustLoginService.buildLoginUser("ST-invalid"))
                .thenThrow(new ValidationException(
                        "CAS_TICKET_INVALID", "CAS ticket could not be validated"));

        assertThatThrownBy(() -> signService.trust("ST-invalid"))
                .isInstanceOf(ValidationException.class);
        verifyNoInteractions(authenticationProvider);
    }

    private static SignViews.LoginRequest request(String username,
                                                   String password,
                                                   String authType,
                                                   String jwtToken,
                                                   String otpCaptcha,
                                                   String state) {
        return new SignViews.LoginRequest(
                null, username, password, state, null, otpCaptcha, null,
                authType, jwtToken, null, null, null, null, null, null, null);
    }
}
