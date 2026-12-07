package cn.tolim.brainid.interactive;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthJwt;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.core.jwt.CongressAudience;
import cn.tolim.brainid.communal.authentication.core.realm.AbstractAuthenticationRealm;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.authentication.core.support.rememberme.AbstractRemeberMeManager;
import cn.tolim.brainid.communal.authentication.core.support.rememberme.RemeberMe;
import cn.tolim.brainid.communal.authentication.otp.AbstractOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.ratelimit.OtpRateLimiter;
import cn.tolim.brainid.communal.authentication.otp.sms.SmsOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.sms.SmsOtpAuthnService;
import cn.tolim.brainid.communal.authentication.otp.token.AbstractOtpTokenStore;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider.AuthType;
import cn.tolim.brainid.communal.authentication.provider.AuthenticationProviderFactory;
import cn.tolim.brainid.communal.authentication.provider.support.cas.CasTrustLoginService;
import cn.tolim.brainid.communal.authentication.provider.twofactor.TwoFactorAuthenticationProvider;
import cn.tolim.brainid.communal.authentication.social.service.SocialSignOnProviderService;
import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.core.config.AuthJwkConfig;
import cn.tolim.brainid.communal.core.config.LoginConfig;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.account.entity.ChangePassword;
import cn.tolim.brainid.communal.data.authorization.OrgDomain;
import cn.tolim.brainid.communal.data.authorization.OrgDomainService;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.organization.entity.Institutions;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import cn.tolim.brainid.communal.data.risk.LoginRiskService;
import cn.tolim.brainid.communal.data.social.entity.SocialsProvider;
import cn.tolim.brainid.communal.data.social.entity.SocialsProviderLogin;
import cn.tolim.brainid.accounts.AccountSelectionService;
import cn.tolim.brainid.devicetrust.DeviceTrustProperties;
import cn.tolim.brainid.devicetrust.DeviceTrustService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.server.ResponseStatusException;

import jakarta.servlet.http.Cookie;

import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class SignServiceTest {

    private static final String CODE_SENT_MESSAGE =
            "If the account exists, a verification code has been sent";

    private static final String REFRESH_COOKIE_PREFIX = "BRAINID_REFRESH_TOKEN=refresh;";

    private AuthTokenService authTokenService;
    private ApplicationConfig applicationConfig;
    private AbstractAuthenticationProvider authenticationProvider;
    private TwoFactorAuthenticationProvider twoFactorAuthenticationProvider;
    private CasTrustLoginService casTrustLoginService;
    private SmsOtpAuthnService smsOtpAuthnService;
    private UserInfoService userInfoService;
    private SocialSignOnProviderService socialSignOnProviderService;
    private OtpRateLimiter otpRateLimiter;
    private LoginRiskService loginRiskService;
    private AbstractRemeberMeManager remeberMeManager;
    private OrgDomainService orgDomainService;
    private OrganizationsService organizationsService;
    private boolean orgRoutingEnforce;
    private AccountSelectionService accountSelectionService;
    private DeviceTrustService deviceTrustService;
    private DeviceTrustProperties deviceTrustProperties;
    private SignService signService;
    private Authentication authentication;
    private AuthJwt authJwt;

    @BeforeEach
    void setUp() {
        authTokenService = mock(AuthTokenService.class);
        applicationConfig = mock(ApplicationConfig.class);
        authenticationProvider = mock(AbstractAuthenticationProvider.class);
        twoFactorAuthenticationProvider = mock(TwoFactorAuthenticationProvider.class);
        casTrustLoginService = mock(CasTrustLoginService.class);
        smsOtpAuthnService = mock(SmsOtpAuthnService.class);
        userInfoService = mock(UserInfoService.class);
        socialSignOnProviderService = mock(SocialSignOnProviderService.class);
        otpRateLimiter = mock(OtpRateLimiter.class);
        when(otpRateLimiter.tryAcquire(anyString(), anyString(), anyInt(), anyInt()))
                .thenReturn(true);
        remeberMeManager = mock(AbstractRemeberMeManager.class);
        loginRiskService = mock(LoginRiskService.class);
        orgDomainService = mock(OrgDomainService.class);
        organizationsService = mock(OrganizationsService.class);
        accountSelectionService = mock(AccountSelectionService.class);
        deviceTrustService = mock(DeviceTrustService.class);
        deviceTrustProperties = deviceTrustProperties(false);
        orgRoutingEnforce = false;
        signService = newSignService(authenticationProvider);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(
                new MockHttpServletRequest(), new MockHttpServletResponse()));
        authentication = new UsernamePasswordAuthenticationToken("alice", null);
        authJwt = new AuthJwt(
                "ticket", "Bearer", "access", "refresh", 60, null,
                "id", "name", "alice", "Alice", "alice@example.test",
                "inst", "BrainID", 0, List.of());
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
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
    void publicSignInWritesTheRefreshTokenIntoAnHttpOnlyCookie() {
        when(authTokenService.validateJwtToken("state")).thenReturn(true);
        when(authenticationProvider.authenticate(any())).thenReturn(authentication);
        when(authTokenService.genAuthJwt(authentication)).thenReturn(authJwt);

        SignViews.Envelope<SignViews.Token> result = signService.signIn(
                request("alice", "secret", AuthType.NORMAL, null, null, "state"));

        assertThat(result.code()).isZero();
        MockHttpServletResponse response = (MockHttpServletResponse) WebContext.getResponse();
        assertThat(response.getHeader("Set-Cookie"))
                .startsWith(REFRESH_COOKIE_PREFIX)
                .contains("HttpOnly")
                .contains("SameSite=Lax")
                .contains("Path=/");
    }

    @Test
    void enforcedDeviceTrustRejectsASignInWithoutADeviceCookie() {
        signService = newSignService(authenticationProvider, deviceTrustProperties(true));
        when(authTokenService.validateJwtToken("state")).thenReturn(true);
        when(authenticationProvider.authenticate(any()))
                .thenReturn(organizationAuthentication(null));

        SignViews.Envelope<SignViews.Token> result = signService.signIn(
                request("alice", "secret", AuthType.NORMAL, null, null, "state"));

        assertThat(result.code()).isEqualTo(2);
        assertThat(result.message()).contains("device");
        assertThat(result.data()).isNull();
        verify(deviceTrustService, never()).isTrusted(anyString(), anyString(), anyString());
        verify(authTokenService, never()).genAuthJwt(any());
    }

    @Test
    void enforcedDeviceTrustRejectsADeviceRegisteredForAnotherAccount() {
        signService = newSignService(authenticationProvider, deviceTrustProperties(true));
        stubDeviceCookie("client-device-01");
        when(authTokenService.validateJwtToken("state")).thenReturn(true);
        when(authenticationProvider.authenticate(any()))
                .thenReturn(organizationAuthentication(null));
        when(deviceTrustService.isTrusted("inst", "id", "client-device-01")).thenReturn(false);

        SignViews.Envelope<SignViews.Token> result = signService.signIn(
                request("alice", "secret", AuthType.NORMAL, null, null, "state"));

        assertThat(result.code()).isEqualTo(2);
        assertThat(result.message()).isEqualTo("The device is not trusted for this account");
        assertThat(result.data()).isNull();
        verify(deviceTrustService).isTrusted("inst", "id", "client-device-01");
        verify(authTokenService, never()).genAuthJwt(any());
    }

    @Test
    void enforcedDeviceTrustAcceptsATrustedDeviceOfTheAccount() {
        signService = newSignService(authenticationProvider, deviceTrustProperties(true));
        stubDeviceCookie("client-device-01");
        Authentication organizationAuthentication = organizationAuthentication(null);
        when(authTokenService.validateJwtToken("state")).thenReturn(true);
        when(authenticationProvider.authenticate(any())).thenReturn(organizationAuthentication);
        when(deviceTrustService.isTrusted("inst", "id", "client-device-01")).thenReturn(true);
        when(authTokenService.genAuthJwt(organizationAuthentication)).thenReturn(authJwt);

        SignViews.Envelope<SignViews.Token> result = signService.signIn(
                request("alice", "secret", AuthType.NORMAL, null, null, "state"));

        assertThat(result.code()).isZero();
        assertThat(result.data().token()).isEqualTo("access");
        verify(deviceTrustService).isTrusted("inst", "id", "client-device-01");
    }

    @Test
    void disabledDeviceTrustSkipsTheDeviceBindingCheck() {
        when(authTokenService.validateJwtToken("state")).thenReturn(true);
        when(authenticationProvider.authenticate(any()))
                .thenReturn(organizationAuthentication(null));
        when(authTokenService.genAuthJwt(any())).thenReturn(authJwt);

        SignViews.Envelope<SignViews.Token> result = signService.signIn(
                request("alice", "secret", AuthType.NORMAL, null, null, "state"));

        assertThat(result.code()).isZero();
        assertThat(result.data().token()).isEqualTo("access");
        verifyNoInteractions(deviceTrustService);
    }

    @Test
    void signInResolvesTheOrganizationFromTheEmailDomain() {
        stubInstAttribute("inst");
        Authentication organizationAuthentication = organizationAuthentication("org-1");
        when(authTokenService.validateJwtToken("state")).thenReturn(true);
        when(authenticationProvider.authenticate(any())).thenReturn(organizationAuthentication);
        when(authTokenService.genAuthJwt(organizationAuthentication)).thenReturn(authJwt);
        when(orgDomainService.resolveDomain("inst", "alice@example.test"))
                .thenReturn(java.util.Optional.of(verifiedDomain("org-1")));
        when(organizationsService.get("org-1", "inst")).thenReturn(organization("org-1", "Acme"));

        SignViews.Envelope<SignViews.Token> result = signService.signIn(
                request("alice@example.test", "secret", AuthType.NORMAL, null, null, "state"));

        assertThat(result.code()).isZero();
        assertThat(result.data().orgId()).isEqualTo("org-1");
        assertThat(result.data().orgName()).isEqualTo("Acme");
    }

    @Test
    void signInRejectsAnAccountOrganizationThatDiffersFromTheEmailDomainWhenEnforced() {
        orgRoutingEnforce = true;
        signService = newSignService(authenticationProvider);
        stubInstAttribute("inst");
        Authentication organizationAuthentication = organizationAuthentication("org-2");
        when(authTokenService.validateJwtToken("state")).thenReturn(true);
        when(authenticationProvider.authenticate(any())).thenReturn(organizationAuthentication);
        when(orgDomainService.resolveDomain("inst", "alice@example.test"))
                .thenReturn(java.util.Optional.of(verifiedDomain("org-1")));

        SignViews.Envelope<SignViews.Token> result = signService.signIn(
                request("alice@example.test", "secret", AuthType.NORMAL, null, null, "state"));

        assertThat(result.code()).isEqualTo(2);
        assertThat(result.message()).isEqualTo("Organization does not match the account domain");
        assertThat(result.data()).isNull();
        verify(authTokenService, never()).genAuthJwt(any());
    }

    @Test
    void signInKeepsTheAccountOrganizationWhenTheEmailDomainMismatchIsNotEnforced() {
        stubInstAttribute("inst");
        Authentication organizationAuthentication = organizationAuthentication("org-2");
        when(authTokenService.validateJwtToken("state")).thenReturn(true);
        when(authenticationProvider.authenticate(any())).thenReturn(organizationAuthentication);
        when(authTokenService.genAuthJwt(organizationAuthentication)).thenReturn(authJwt);
        when(orgDomainService.resolveDomain("inst", "alice@example.test"))
                .thenReturn(java.util.Optional.of(verifiedDomain("org-1")));
        when(organizationsService.get("org-2", "inst")).thenReturn(organization("org-2", "Beta"));

        SignViews.Envelope<SignViews.Token> result = signService.signIn(
                request("alice@example.test", "secret", AuthType.NORMAL, null, null, "state"));

        assertThat(result.code()).isZero();
        assertThat(result.data().orgId()).isEqualTo("org-2");
        assertThat(result.data().orgName()).isEqualTo("Beta");
    }

    @Test
    void organizationResolutionReturnsTheVerifiedOrganizationMapping() {
        stubInstAttribute("inst");
        when(orgDomainService.resolveDomain("inst", "alice@example.test"))
                .thenReturn(java.util.Optional.of(verifiedDomain("org-1")));
        when(organizationsService.get("org-1", "inst")).thenReturn(organization("org-1", "Acme"));

        SignViews.OrgResolution resolution = signService.resolveOrganization(
                "alice@example.test", null);

        assertThat(resolution.orgId()).isEqualTo("org-1");
        assertThat(resolution.orgName()).isEqualTo("Acme");
        assertThat(resolution.domain()).isEqualTo("example.test");
    }

    @Test
    void organizationResolutionHidesUnmappedDomainsBehindNotFound() {
        stubInstAttribute("inst");
        when(orgDomainService.resolveDomain("inst", "alice@unknown.test"))
                .thenReturn(java.util.Optional.empty());

        assertThatThrownBy(() -> signService.resolveOrganization("alice@unknown.test", null))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("No organization matches");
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
    void mfaRejectsRequestWithoutSecondFactorProof() {
        SignViews.Envelope<SignViews.Token> result = signService.completeTwoFactor(
                recoveryRequest("two-factor-jwt", " "));

        assertThat(result.code()).isEqualTo(2);
        assertThat(result.message()).isEqualTo("Two-factor verification is required");
        verifyNoInteractions(twoFactorAuthenticationProvider);
    }

    @Test
    void mfaRecoveryCodeUsesRecoveryPath() {
        when(twoFactorAuthenticationProvider.doRecoveryAuthenticate(any()))
                .thenReturn(authentication);
        when(authTokenService.genAuthJwt(authentication)).thenReturn(authJwt);

        SignViews.Envelope<SignViews.Token> result = signService.completeTwoFactor(
                recoveryRequest("two-factor-jwt", "ABCDE-FGHJK"));

        assertThat(result.code()).isZero();
        assertThat(result.data().token()).isEqualTo("access");
        verify(twoFactorAuthenticationProvider).doRecoveryAuthenticate(any());
        verify(twoFactorAuthenticationProvider, never()).doAuthenticate(any());
    }

    @Test
    void mfaRecoveryCodeFailureReturnsGenericMessage() {
        when(twoFactorAuthenticationProvider.doRecoveryAuthenticate(any()))
                .thenThrow(new BadCredentialsException("recovery code rejected"));

        SignViews.Envelope<SignViews.Token> result = signService.completeTwoFactor(
                recoveryRequest("two-factor-jwt", "ABCDE-FGHJK"));

        assertThat(result.code()).isEqualTo(2);
        assertThat(result.message()).isEqualTo("Two-factor authentication failed");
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
    void passwordResetCodeReturnsGenericMessageForUnknownAccount() {
        when(authTokenService.validateJwtToken("state")).thenReturn(true);
        when(authenticationProvider.loadUserInfo("nobody", "")).thenReturn(null);

        SignViews.Envelope<Void> result = signService.sendPasswordResetCode(
                new SignViews.PasswordResetRequest("nobody", "state"));

        assertThat(result.code()).isZero();
        assertThat(result.message()).isEqualTo(CODE_SENT_MESSAGE);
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
        assertThat(result.message()).isEqualTo(CODE_SENT_MESSAGE);
        verify(otpAuthn).produce(user);
    }

    @Test
    void passwordResetCodeHidesDeliveryFailure() {
        when(authTokenService.validateJwtToken("state")).thenReturn(true);
        when(authenticationProvider.loadUserInfo("alice", "")).thenReturn(user());
        AbstractOtpAuthn otpAuthn = mock(AbstractOtpAuthn.class);
        when(smsOtpAuthnService.getByInstId("inst")).thenReturn(otpAuthn);
        when(otpAuthn.produce(any())).thenReturn(false);

        SignViews.Envelope<Void> result = signService.sendPasswordResetCode(
                new SignViews.PasswordResetRequest("alice", "state"));

        assertThat(result.code()).isZero();
        assertThat(result.message()).isEqualTo(CODE_SENT_MESSAGE);
    }

    @Test
    void passwordResetCodeHonoursSharedRateLimit() {
        when(authTokenService.validateJwtToken("state")).thenReturn(true);
        when(otpRateLimiter.tryAcquire(eq("password_reset_send"), eq("alice"), eq(1), eq(60)))
                .thenReturn(false);

        SignViews.Envelope<Void> result = signService.sendPasswordResetCode(
                new SignViews.PasswordResetRequest("alice", "state"));

        assertThat(result.code()).isEqualTo(2);
        assertThat(result.message()).isEqualTo("Please wait before requesting another code");
        verify(authenticationProvider, never()).loadUserInfo(anyString(), anyString());
    }

    @Test
    void mobileOtpReturnsGenericMessageForUnknownNumber() {
        when(authTokenService.validateJwtToken("state")).thenReturn(true);
        when(authenticationProvider.loadUserInfo("13800000000", "")).thenReturn(null);

        SignViews.Envelope<Void> result = signService.sendMobileOtp(
                new SignViews.OtpRequest("13800000000", "state"));

        assertThat(result.code()).isZero();
        assertThat(result.message()).isEqualTo(CODE_SENT_MESSAGE);
        verifyNoInteractions(smsOtpAuthnService);
    }

    @Test
    void mobileOtpSendsCodeForRegisteredNumber() {
        when(authTokenService.validateJwtToken("state")).thenReturn(true);
        when(authenticationProvider.loadUserInfo("13800000000", "")).thenReturn(user());
        AbstractOtpAuthn otpAuthn = mock(AbstractOtpAuthn.class);
        when(smsOtpAuthnService.getByInstId("inst")).thenReturn(otpAuthn);
        when(otpAuthn.produce(any())).thenReturn(true);

        SignViews.Envelope<Void> result = signService.sendMobileOtp(
                new SignViews.OtpRequest("13800000000", "state"));

        assertThat(result.code()).isZero();
        assertThat(result.message()).isEqualTo(CODE_SENT_MESSAGE);
        verify(otpAuthn).produce(any());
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
    void resetPasswordHidesUnknownAccount() {
        when(authTokenService.validateJwtToken("state")).thenReturn(true);
        when(authenticationProvider.loadUserInfo("nobody", "")).thenReturn(null);

        SignViews.Envelope<Void> result = signService.resetPassword(
                confirm("nobody", "123456", "NewPassw0rd!", "NewPassw0rd!", "state"));

        assertThat(result.code()).isEqualTo(2);
        assertThat(result.message()).isEqualTo("Invalid verification code");
        verifyNoInteractions(smsOtpAuthnService);
    }

    @Test
    void resetPasswordHonoursSharedAttemptLimit() {
        when(authTokenService.validateJwtToken("state")).thenReturn(true);
        when(otpRateLimiter.tryAcquire(
                eq("password_reset_attempt"), eq("alice"), eq(5), eq(300)))
                .thenReturn(false);

        SignViews.Envelope<Void> result = signService.resetPassword(
                confirm("alice", "123456", "NewPassw0rd!", "NewPassw0rd!", "state"));

        assertThat(result.code()).isEqualTo(2);
        assertThat(result.message()).isEqualTo("Too many attempts. Please try again later");
        verify(authenticationProvider, never()).loadUserInfo(anyString(), anyString());
        verify(userInfoService, never()).changePassword(any(), anyBoolean());
    }

    @Test
    void resetPasswordUpdatesPasswordAfterValidCode() {
        UserInfo user = user();
        when(authTokenService.validateJwtToken("state")).thenReturn(true);
        when(authenticationProvider.loadUserInfo("alice", "")).thenReturn(user);
        AbstractOtpAuthn otpAuthn = mock(AbstractOtpAuthn.class);
        AbstractOtpTokenStore tokenStore = mock(AbstractOtpTokenStore.class);
        when(smsOtpAuthnService.getByInstId("inst")).thenReturn(otpAuthn);
        when(otpAuthn.getOptTokenStore()).thenReturn(tokenStore);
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
        verify(tokenStore).invalidateAll(user);
        verify(otpRateLimiter).reset("password_reset_attempt", "alice");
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
    void optionsExposeLoginCapabilitiesForTheCurrentInstitution() {
        LoginConfig loginConfig = new LoginConfig();
        loginConfig.setMfa(true);
        when(applicationConfig.getLoginConfig()).thenReturn(loginConfig);
        when(authTokenService.genRandomJwt()).thenReturn("random-jwt");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.getSession().setAttribute(WebConstants.CURRENT_INST, institution());
        RequestContextHolder.setRequestAttributes(
                new ServletRequestAttributes(request, new MockHttpServletResponse()));
        SocialsProvider wechat = new SocialsProvider();
        wechat.setProvider("WeChatOpen");
        SocialsProviderLogin socials =
                new SocialsProviderLogin(List.of(wechat));
        socials.setQrScan("wecom");
        when(socialSignOnProviderService.loadSocials("inst")).thenReturn(socials);
        when(smsOtpAuthnService.getByInstId("inst")).thenReturn(mock(SmsOtpAuthn.class));

        SignViews.Envelope<SignViews.LoginOptions> result = signService.options();

        assertThat(result.code()).isZero();
        SignViews.LoginOptions options = result.data();
        assertThat(options.state()).isEqualTo("random-jwt");
        assertThat(options.mfaEnabled()).isTrue();
        assertThat(options.phoneLoginEnabled()).isTrue();
        assertThat(options.socialProviders()).containsExactly("wechatopen");
        assertThat(options.qrEnabled()).isTrue();
    }

    @Test
    void optionsWithoutInstitutionReportNoCapabilities() {
        LoginConfig loginConfig = new LoginConfig();
        loginConfig.setMfa(true);
        when(applicationConfig.getLoginConfig()).thenReturn(loginConfig);
        when(authTokenService.genRandomJwt()).thenReturn("random-jwt");
        MockHttpServletRequest request = new MockHttpServletRequest();
        RequestContextHolder.setRequestAttributes(
                new ServletRequestAttributes(request, new MockHttpServletResponse()));

        SignViews.Envelope<SignViews.LoginOptions> result = signService.options();

        assertThat(result.code()).isZero();
        SignViews.LoginOptions options = result.data();
        assertThat(options.mfaEnabled()).isTrue();
        assertThat(options.phoneLoginEnabled()).isFalse();
        assertThat(options.socialProviders()).isEmpty();
        assertThat(options.qrEnabled()).isFalse();
        verifyNoInteractions(socialSignOnProviderService, smsOtpAuthnService);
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
        when(authTokenService.createCongress(admin, CongressAudience.MANAGEMENT))
                .thenReturn("congress-ticket");

        SignViews.Envelope<String> result = signService.createCongress(admin);

        assertThat(result.code()).isZero();
        assertThat(result.data()).isEqualTo("congress-ticket");
    }

    @Test
    void createUserCenterCongressAllowsNonAdministrator() {
        SignPrincipal principal = new SignPrincipal();
        principal.setRoleAdministrators(false);
        Authentication user = mock(Authentication.class);
        when(user.getPrincipal()).thenReturn(principal);
        when(authTokenService.createCongress(user, CongressAudience.UC))
                .thenReturn("uc-ticket");

        SignViews.Envelope<String> result =
                signService.createCongress(user, CongressAudience.UC);

        assertThat(result.code()).isZero();
        assertThat(result.data()).isEqualTo("uc-ticket");
    }

    @Test
    void resetPasswordConfirmationWorksWithRealmBackedProviderFactory() {
        UserInfo user = user();
        when(authTokenService.validateJwtToken("state")).thenReturn(true);
        AbstractAuthenticationRealm realm = mock(AbstractAuthenticationRealm.class);
        when(realm.loadUserInfo("alice", "")).thenReturn(user);
        AuthenticationProviderFactory provider =
                new AuthenticationProviderFactory(realm, mock(SessionManager.class));
        AbstractOtpAuthn otpAuthn = mock(AbstractOtpAuthn.class);
        AbstractOtpTokenStore tokenStore = mock(AbstractOtpTokenStore.class);
        when(smsOtpAuthnService.getByInstId("inst")).thenReturn(otpAuthn);
        when(otpAuthn.getOptTokenStore()).thenReturn(tokenStore);
        when(otpAuthn.validate(any(UserInfo.class), eq("123456"))).thenReturn(true);
        when(userInfoService.changePassword(any(), eq(true))).thenReturn(true);

        SignViews.Envelope<Void> result = newSignService(provider).resetPassword(
                confirm("alice", "123456", "NewPassw0rd!", "NewPassw0rd!", "state"));

        assertThat(result.code()).isZero();
        verify(userInfoService).changePassword(any(ChangePassword.class), eq(true));
        verify(tokenStore).invalidateAll(user);
    }

    @Test
    void passwordResetCodeDispatchWorksWithRealmBackedProviderFactory() {
        UserInfo user = user();
        when(authTokenService.validateJwtToken("state")).thenReturn(true);
        AbstractAuthenticationRealm realm = mock(AbstractAuthenticationRealm.class);
        when(realm.loadUserInfo("alice", "")).thenReturn(user);
        AuthenticationProviderFactory provider =
                new AuthenticationProviderFactory(realm, mock(SessionManager.class));
        AbstractOtpAuthn otpAuthn = mock(AbstractOtpAuthn.class);
        when(smsOtpAuthnService.getByInstId("inst")).thenReturn(otpAuthn);
        when(otpAuthn.produce(user)).thenReturn(true);

        SignViews.Envelope<Void> result = newSignService(provider).sendPasswordResetCode(
                new SignViews.PasswordResetRequest("alice", "state"));

        assertThat(result.code()).isZero();
        assertThat(result.message()).isEqualTo(CODE_SENT_MESSAGE);
        verify(otpAuthn).produce(user);
    }

    @Test
    void rememberMeLoadsUserByStoredUserId() throws Exception {
        RemeberMe rememberMe = new RemeberMe();
        rememberMe.setId("remember-me-id");
        rememberMe.setUserId("id");
        rememberMe.setUsername("alice");
        rememberMe.setExpirationTime(new Date(System.currentTimeMillis() + 60_000));
        when(remeberMeManager.resolve("remember-token")).thenReturn(rememberMe);
        UserInfo user = user();
        when(authenticationProvider.loadUserInfoById("id")).thenReturn(user);
        when(authenticationProvider.createOnlineTicket(any(), eq(user)))
                .thenReturn((UsernamePasswordAuthenticationToken) authentication);
        when(authTokenService.genAuthJwt(authentication)).thenReturn(authJwt);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("BRAINID_REMEMBER_ME", "remember-token"));
        RequestContextHolder.setRequestAttributes(
                new ServletRequestAttributes(request, new MockHttpServletResponse()));

        SignViews.Envelope<SignViews.Token> result = signService.rememberMe(request);

        assertThat(result.code()).isZero();
        verify(authenticationProvider).loadUserInfoById("id");
        verify(authenticationProvider, never()).loadUserInfo(anyString(), anyString());
    }

    @Test
    void rememberMeWithoutStoredUserIdReturnsEmptySuccess() throws Exception {
        RemeberMe rememberMe = new RemeberMe();
        rememberMe.setId("remember-me-id");
        rememberMe.setUsername("alice");
        rememberMe.setExpirationTime(new Date(System.currentTimeMillis() + 60_000));
        when(remeberMeManager.resolve("remember-token")).thenReturn(rememberMe);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("BRAINID_REMEMBER_ME", "remember-token"));

        SignViews.Envelope<SignViews.Token> result = signService.rememberMe(request);

        assertThat(result.code()).isZero();
        assertThat(result.data()).isNull();
        verify(authenticationProvider, never()).loadUserInfo(anyString(), anyString());
        verify(authenticationProvider, never()).createOnlineTicket(any(), any());
    }

    @Test
    void rememberMeWithoutCookieReturnsEmptySuccess() {
        SignViews.Envelope<SignViews.Token> result =
                signService.rememberMe(new MockHttpServletRequest());

        assertThat(result.code()).isZero();
        assertThat(result.data()).isNull();
        verifyNoInteractions(remeberMeManager);
    }

    @Test
    void expiredRememberMeReturnsEmptySuccess() throws Exception {
        RemeberMe rememberMe = new RemeberMe();
        rememberMe.setId("remember-me-id");
        rememberMe.setUserId("id");
        rememberMe.setUsername("alice");
        rememberMe.setExpirationTime(new Date(System.currentTimeMillis() - 1_000));
        when(remeberMeManager.resolve("remember-token")).thenReturn(rememberMe);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("BRAINID_REMEMBER_ME", "remember-token"));

        SignViews.Envelope<SignViews.Token> result = signService.rememberMe(request);

        assertThat(result.code()).isZero();
        assertThat(result.data()).isNull();
        verify(authenticationProvider, never()).createOnlineTicket(any(), any());
    }

    @Test
    void rememberMePropagatesUnexpectedFailures() throws Exception {
        when(remeberMeManager.resolve("remember-token"))
                .thenThrow(new IllegalStateException("database unavailable"));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("BRAINID_REMEMBER_ME", "remember-token"));

        assertThatThrownBy(() -> signService.rememberMe(request))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Remember-me login failed");
    }

    @Test
    void clearRememberMeWithoutCurrentUserStillRemovesRecordAndCookie() throws Exception {
        RemeberMe rememberMe = new RemeberMe();
        rememberMe.setId("remember-me-id");
        rememberMe.setUsername("alice");
        when(remeberMeManager.resolve("remember-token")).thenReturn(rememberMe);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("BRAINID_REMEMBER_ME", "remember-token"));
        MockHttpServletResponse response = new MockHttpServletResponse();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request, response));

        signService.clearRememberMe(null);

        verify(remeberMeManager).remove("alice");
        assertThat(response.getHeader("Set-Cookie")).containsIgnoringCase("max-age=0");
    }

    @Test
    void clearRememberMeWithoutCurrentUserIgnoresUnreadableCookie() throws Exception {
        when(remeberMeManager.resolve("broken-token"))
                .thenThrow(new IllegalArgumentException("bad token"));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("BRAINID_REMEMBER_ME", "broken-token"));
        MockHttpServletResponse response = new MockHttpServletResponse();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request, response));

        signService.clearRememberMe(null);

        verify(remeberMeManager, never()).remove(anyString());
        assertThat(response.getHeader("Set-Cookie")).containsIgnoringCase("max-age=0");
    }

    private SignService newSignService(AbstractAuthenticationProvider provider) {
        return newSignService(provider, deviceTrustProperties);
    }

    private SignService newSignService(AbstractAuthenticationProvider provider,
                                       DeviceTrustProperties trustProperties) {
        return new SignService(
                authTokenService,
                applicationConfig,
                provider,
                twoFactorAuthenticationProvider,
                casTrustLoginService,
                mock(OAuthDtoMapper.class),
                smsOtpAuthnService,
                remeberMeManager,
                userInfoService,
                socialSignOnProviderService,
                otpRateLimiter,
                loginRiskService,
                orgDomainService,
                organizationsService,
                accountSelectionService,
                deviceTrustService,
                trustProperties,
                refreshTokenCookie(),
                orgRoutingEnforce);
    }

    private static RefreshTokenCookie refreshTokenCookie() {
        AuthJwkConfig authJwkConfig = mock(AuthJwkConfig.class);
        when(authJwkConfig.getRefreshExpires()).thenReturn(86400);
        return new RefreshTokenCookie(authJwkConfig, false);
    }

    private static DeviceTrustProperties deviceTrustProperties(boolean enforce) {
        return new DeviceTrustProperties(enforce, "BRAINID_TRUSTED_DEVICE", true, "Lax", 31536000L);
    }

    private void stubInstAttribute(String instId) {
        Institutions institution = new Institutions();
        institution.setId(instId);
        WebContext.getSession().setAttribute(WebConstants.CURRENT_INST, institution);
    }

    private void stubDeviceCookie(String deviceId) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("BRAINID_TRUSTED_DEVICE", deviceId));
        RequestContextHolder.setRequestAttributes(
                new ServletRequestAttributes(request, new MockHttpServletResponse()));
    }

    private static Authentication organizationAuthentication(String orgId) {
        UserInfo user = user();
        user.setOrgId(orgId);
        return new UsernamePasswordAuthenticationToken(new SignPrincipal(user), null);
    }

    private static OrgDomain verifiedDomain(String orgId) {
        return new OrgDomain("domain-1", "inst", orgId, "example.test", "admin-1", null);
    }

    private static Organizations organization(String orgId, String orgName) {
        Organizations organization = new Organizations();
        organization.setId(orgId);
        organization.setOrgName(orgName);
        return organization;
    }

    private static Institutions institution() {
        Institutions institution = new Institutions();
        institution.setId("inst");
        return institution;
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
                authType, jwtToken, null, null, null, null, null, null, null, null);
    }

    private static SignViews.LoginRequest recoveryRequest(String jwtToken, String recoveryCode) {
        return new SignViews.LoginRequest(
                null, "alice", null, null, null, null, null,
                null, jwtToken, null, null, null, null, null, null, null, recoveryCode);
    }
}
