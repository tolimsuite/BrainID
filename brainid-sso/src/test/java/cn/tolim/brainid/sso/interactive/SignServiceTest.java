package cn.tolim.brainid.sso.interactive;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthJwt;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.otp.AbstractOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.sms.SmsOtpAuthnService;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider.AuthType;
import cn.tolim.brainid.communal.authentication.provider.support.cas.CasTrustLoginService;
import cn.tolim.brainid.communal.authentication.provider.twofactor.TwoFactorAuthenticationProvider;
import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.account.entity.ChangePassword;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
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
    private SmsOtpAuthnService smsOtpAuthnService;
    private UserInfoService userInfoService;
    private SignService signService;
    private Authentication authentication;
    private AuthJwt authJwt;

    @BeforeEach
    void setUp() {
        authTokenService = mock(AuthTokenService.class);
        authenticationProvider = mock(AbstractAuthenticationProvider.class);
        twoFactorAuthenticationProvider = mock(TwoFactorAuthenticationProvider.class);
        casTrustLoginService = mock(CasTrustLoginService.class);
        smsOtpAuthnService = mock(SmsOtpAuthnService.class);
        userInfoService = mock(UserInfoService.class);
        signService = new SignService(
                authTokenService,
                mock(ApplicationConfig.class),
                authenticationProvider,
                twoFactorAuthenticationProvider,
                casTrustLoginService,
                mock(SsoDtoMapper.class),
                smsOtpAuthnService,
                mock(cn.tolim.brainid.communal.authentication.core.support.rememberme
                        .AbstractRemeberMeManager.class),
                userInfoService);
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
    void publicSignInRejectsPasswordlessNormalAuthentication() {        when(authTokenService.validateJwtToken("state")).thenReturn(true);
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

    @Test
    void passwordResetCodeRejectsInvalidState() {
        SignViews.Envelope<Void> result = signService.sendPasswordResetCode(
                new SignViews.PasswordResetRequest("alice", "invalid"));

        assertThat(result.code()).isEqualTo(2);
        assertThat(result.message()).isEqualTo("Invalid login state");
        verifyNoInteractions(authenticationProvider, smsOtpAuthnService);
    }

    @Test
    void passwordResetCodeRejectsUnknownAccount() {
        when(authTokenService.validateJwtToken("state")).thenReturn(true);
        when(authenticationProvider.loadUserInfo("nobody", "")).thenReturn(null);

        SignViews.Envelope<Void> result = signService.sendPasswordResetCode(
                new SignViews.PasswordResetRequest("nobody", "state"));

        assertThat(result.code()).isEqualTo(2);
        assertThat(result.message()).isEqualTo("Account is not registered");
        verifyNoInteractions(smsOtpAuthnService);
    }

    @Test
    void passwordResetCodeSendsOtpForRegisteredAccount() {
        UserInfo user = user();
        when(authTokenService.validateJwtToken("state")).thenReturn(true);
        when(authenticationProvider.loadUserInfo("alice", "")).thenReturn(user);
        AbstractOtpAuthn otpAuthn = mock(AbstractOtpAuthn.class);
        when(smsOtpAuthnService.getByInstId("inst")).thenReturn(otpAuthn);
        when(otpAuthn.produce(any())).thenReturn(true);

        SignViews.Envelope<Void> result = signService.sendPasswordResetCode(
                new SignViews.PasswordResetRequest("alice", "state"));

        assertThat(result.code()).isZero();
        verify(otpAuthn).produce(user);
    }

    @Test
    void resetPasswordRejectsInvalidCode() {
        when(authTokenService.validateJwtToken("state")).thenReturn(true);
        when(authenticationProvider.loadUserInfo("alice", "")).thenReturn(user());
        AbstractOtpAuthn otpAuthn = mock(AbstractOtpAuthn.class);
        when(smsOtpAuthnService.getByInstId("inst")).thenReturn(otpAuthn);
        when(otpAuthn.validate(any(UserInfo.class), eq("000000"))).thenReturn(false);

        SignViews.Envelope<Void> result = signService.resetPassword(
                confirm("alice", "000000", "NewPassw0rd!", "NewPassw0rd!", "state"));

        assertThat(result.code()).isEqualTo(2);
        assertThat(result.message()).isEqualTo("Invalid verification code");
        verify(userInfoService, never()).changePassword(any(), anyBoolean());
    }

    @Test
    void resetPasswordUpdatesPasswordAfterValidCode() {
        when(authTokenService.validateJwtToken("state")).thenReturn(true);
        when(authenticationProvider.loadUserInfo("alice", "")).thenReturn(user());
        AbstractOtpAuthn otpAuthn = mock(AbstractOtpAuthn.class);
        when(smsOtpAuthnService.getByInstId("inst")).thenReturn(otpAuthn);
        when(otpAuthn.validate(any(UserInfo.class), eq("123456"))).thenReturn(true);
        when(userInfoService.changePassword(any(), eq(true))).thenReturn(true);

        SignViews.Envelope<Void> result = signService.resetPassword(
                confirm("alice", "123456", "NewPassw0rd!", "NewPassw0rd!", "state"));

        assertThat(result.code()).isZero();
        ArgumentCaptor<ChangePassword> captor = ArgumentCaptor.forClass(ChangePassword.class);
        verify(userInfoService).changePassword(captor.capture(), eq(true));
        ChangePassword changePassword = captor.getValue();
        assertThat(changePassword.getUsername()).isEqualTo("alice");
        assertThat(changePassword.getUserId()).isEqualTo("id");
        assertThat(changePassword.getInstId()).isEqualTo("inst");
        assertThat(changePassword.getPassword()).isEqualTo("NewPassw0rd!");
    }

    @Test
    void resetPasswordReportsPolicyFailure() {
        when(authTokenService.validateJwtToken("state")).thenReturn(true);
        when(authenticationProvider.loadUserInfo("alice", "")).thenReturn(user());
        AbstractOtpAuthn otpAuthn = mock(AbstractOtpAuthn.class);
        when(smsOtpAuthnService.getByInstId("inst")).thenReturn(otpAuthn);
        when(otpAuthn.validate(any(UserInfo.class), eq("123456"))).thenReturn(true);
        when(userInfoService.changePassword(any(), eq(true))).thenReturn(false);

        SignViews.Envelope<Void> result = signService.resetPassword(
                confirm("alice", "123456", "weak", "weak", "state"));

        assertThat(result.code()).isEqualTo(2);
        assertThat(result.message())
                .isEqualTo("Password does not meet the policy requirements");
    }

    @Test
    void resetPasswordRejectsMismatchedConfirmation() {
        when(authTokenService.validateJwtToken("state")).thenReturn(true);

        SignViews.Envelope<Void> result = signService.resetPassword(
                confirm("alice", "123456", "NewPassw0rd!", "OtherPassw0rd!", "state"));

        assertThat(result.code()).isEqualTo(2);
        assertThat(result.message()).isEqualTo("The passwords do not match");
        verifyNoInteractions(authenticationProvider, userInfoService);
    }

    @Test
    void createCongressRejectsNonAdministrator() {
        SignPrincipal principal = new SignPrincipal();
        principal.setRoleAdministrators(false);
        Authentication nonAdmin = mock(Authentication.class);
        when(nonAdmin.getPrincipal()).thenReturn(principal);

        assertThatThrownBy(() -> signService.createCongress(nonAdmin))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> assertThat(
                        ((ResponseStatusException) exception).getStatusCode())
                        .isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void createCongressReturnsTicketForAdministrator() {
        SignPrincipal principal = new SignPrincipal();
        principal.setRoleAdministrators(true);
        Authentication admin = mock(Authentication.class);
        when(admin.getPrincipal()).thenReturn(principal);
        when(authTokenService.createCongress(admin)).thenReturn("congress-ticket");

        SignViews.Envelope<String> result = signService.createCongress(admin);

        assertThat(result.code()).isZero();
        assertThat(result.data()).isEqualTo("congress-ticket");
    }

    private static UserInfo user() {
        UserInfo user = new UserInfo();
        user.setId("id");
        user.setUsername("alice");
        user.setInstId("inst");
        return user;
    }

    private static SignViews.PasswordResetConfirm confirm(String account,
                                                          String code,
                                                          String password,
                                                          String confirmPassword,
                                                          String state) {
        return new SignViews.PasswordResetConfirm(
                account, code, password, confirmPassword, state);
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
