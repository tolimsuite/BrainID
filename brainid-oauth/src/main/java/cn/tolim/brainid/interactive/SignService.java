package cn.tolim.brainid.interactive;

import cn.tolim.brainid.communal.authentication.core.LoginCredential;
import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthJwt;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.core.jwt.CongressAudience;
import cn.tolim.brainid.communal.authentication.core.support.rememberme.AbstractRemeberMeManager;
import cn.tolim.brainid.communal.authentication.core.support.rememberme.RemeberMe;
import cn.tolim.brainid.communal.authentication.otp.AbstractOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.ratelimit.OtpRateLimiter;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider.AuthType;
import cn.tolim.brainid.communal.authentication.otp.sms.SmsOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.sms.SmsOtpAuthnService;
import cn.tolim.brainid.communal.authentication.social.service.SocialSignOnProviderService;
import cn.tolim.brainid.communal.data.account.entity.ChangePassword;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.authentication.provider.support.cas.CasTrustLoginService;
import cn.tolim.brainid.communal.authentication.provider.twofactor.TwoFactorAuthenticationProvider;
import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.core.constant.auth.ConstsLoginType;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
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
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.text.ParseException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

@Service
public class SignService {

    private static final Logger _logger = LoggerFactory.getLogger(SignService.class);
    private static final int MOBILE_OTP_INTERVAL_SECONDS = 60;
    private static final int PASSWORD_RESET_INTERVAL_SECONDS = 60;
    private static final int PASSWORD_RESET_MAX_ATTEMPTS = 5;
    private static final int PASSWORD_RESET_ATTEMPT_WINDOW_SECONDS = 300;
    private static final String MOBILE_OTP_SEND_SCOPE = "mobile_otp_send";
    private static final String PASSWORD_RESET_SEND_SCOPE = "password_reset_send";
    private static final String PASSWORD_RESET_ATTEMPT_SCOPE = "password_reset_attempt";
    private static final String CODE_SENT_MESSAGE =
            "If the account exists, a verification code has been sent";
    private static final String ORG_MISMATCH_MESSAGE =
            "Organization does not match the account domain";
    private static final String ORG_RESOLVE_SCOPE = "org_resolve";
    private static final int ORG_RESOLVE_MAX_LOOKUPS = 20;
    private static final int ORG_RESOLVE_WINDOW_SECONDS = 60;
    private static final String REMEMBER_ME_COOKIE = "BRAINID_REMEMBER_ME";
    private static final String DEVICE_TRUST_MESSAGE =
            "The device is not trusted for this account";

    private final AuthTokenService authTokenService;
    private final ApplicationConfig applicationConfig;
    private final AbstractAuthenticationProvider authenticationProvider;
    private final TwoFactorAuthenticationProvider twoFactorAuthenticationProvider;
    private final CasTrustLoginService casTrustLoginService;
    private final OAuthDtoMapper dtoMapper;
    private final SmsOtpAuthnService smsOtpAuthnService;
    private final AbstractRemeberMeManager remeberMeManager;
    private final UserInfoService userInfoService;
    private final SocialSignOnProviderService socialSignOnProviderService;
    private final OtpRateLimiter otpRateLimiter;
    private final LoginRiskService loginRiskService;
    private final OrgDomainService orgDomainService;
    private final OrganizationsService organizationsService;
    private final AccountSelectionService accountSelectionService;
    private final DeviceTrustService deviceTrustService;
    private final DeviceTrustProperties deviceTrustProperties;
    private final RefreshTokenCookie refreshTokenCookie;
    private final boolean orgRoutingEnforce;

    public SignService(AuthTokenService authTokenService,
                       ApplicationConfig applicationConfig,
                       AbstractAuthenticationProvider authenticationProvider,
                       TwoFactorAuthenticationProvider twoFactorAuthenticationProvider,
                       CasTrustLoginService casTrustLoginService,
                       OAuthDtoMapper dtoMapper,
                       SmsOtpAuthnService smsOtpAuthnService,
                       AbstractRemeberMeManager remeberMeManager,
                       UserInfoService userInfoService,
                       SocialSignOnProviderService socialSignOnProviderService,
                       OtpRateLimiter otpRateLimiter,
                       LoginRiskService loginRiskService,
                       OrgDomainService orgDomainService,
                       OrganizationsService organizationsService,
                       AccountSelectionService accountSelectionService,
                       DeviceTrustService deviceTrustService,
                       DeviceTrustProperties deviceTrustProperties,
                       RefreshTokenCookie refreshTokenCookie,
                       @Value("${brainid.login.org-routing.enforce:false}")
                       boolean orgRoutingEnforce) {
        this.authTokenService = authTokenService;
        this.applicationConfig = applicationConfig;
        this.authenticationProvider = authenticationProvider;
        this.twoFactorAuthenticationProvider = twoFactorAuthenticationProvider;
        this.casTrustLoginService = casTrustLoginService;
        this.dtoMapper = dtoMapper;
        this.smsOtpAuthnService = smsOtpAuthnService;
        this.remeberMeManager = remeberMeManager;
        this.userInfoService = userInfoService;
        this.socialSignOnProviderService = socialSignOnProviderService;
        this.otpRateLimiter = otpRateLimiter;
        this.loginRiskService = loginRiskService;
        this.orgDomainService = orgDomainService;
        this.organizationsService = organizationsService;
        this.accountSelectionService = accountSelectionService;
        this.deviceTrustService = deviceTrustService;
        this.deviceTrustProperties = deviceTrustProperties;
        this.refreshTokenCookie = refreshTokenCookie;
        this.orgRoutingEnforce = orgRoutingEnforce;
    }

    public SignViews.Envelope<SignViews.LoginOptions> options() {
        Institutions institution = WebContext.getInst();
        SignViews.InstitutionSummary institutionSummary = institution == null
                ? null : dtoMapper.view(institution, SignViews.InstitutionSummary.class);
        String captcha = applicationConfig.getLoginConfig().isCaptcha()
                ? applicationConfig.getLoginConfig().getCaptchaType()
                : "NONE";
        boolean mfaEnabled = applicationConfig.getLoginConfig().isMfa();
        boolean phoneLoginEnabled = false;
        List<String> socialProviders = List.of();
        boolean qrEnabled = false;
        String instId = institution == null ? null : institution.getId();
        if (StringUtils.hasText(instId)) {
            try {
                phoneLoginEnabled = mfaEnabled
                        && smsOtpAuthnService.getByInstId(instId) instanceof SmsOtpAuthn;
            } catch (RuntimeException exception) {
                _logger.warn("Failed to resolve the SMS login capability for institution {}",
                        instId, exception);
            }
            try {
                SocialsProviderLogin socials = socialSignOnProviderService.loadSocials(instId);
                socialProviders = socials.getProviders().stream()
                        .map(SocialsProvider::getProvider)
                        .filter(StringUtils::hasText)
                        .map(provider -> provider.toLowerCase(Locale.ROOT))
                        .distinct()
                        .toList();
                qrEnabled = StringUtils.hasText(socials.getQrScan());
            } catch (RuntimeException exception) {
                _logger.warn("Failed to resolve the social login options for institution {}",
                        instId, exception);
            }
        }
        return SignViews.Envelope.success(new SignViews.LoginOptions(
                institutionSummary, captcha, authTokenService.genRandomJwt(),
                mfaEnabled, phoneLoginEnabled, socialProviders, qrEnabled));
    }

    public SignViews.Envelope<SignViews.Token> signIn(SignViews.LoginRequest request) {
        if (!authTokenService.validateJwtToken(request.state())) {
            return SignViews.Envelope.failure("Invalid login state");
        }
        enforceSignInRisk(request);
        try {
            Authentication authentication = authenticationProvider.authenticate(credential(request));
            OrgDomainRouting.Route route = routeOrganization(request, authentication);
            if (route.rejected()) {
                return SignViews.Envelope.failure(ORG_MISMATCH_MESSAGE);
            }
            if (authentication != null && !deviceTrusted(authentication)) {
                return SignViews.Envelope.failure(DEVICE_TRUST_MESSAGE);
            }
            return authenticated(authentication, request.remeberMe(), route.orgId());
        } catch (AuthenticationException exception) {
            return SignViews.Envelope.failure(exception.getMessage());
        }
    }

    public SignViews.OrgResolution resolveOrganization(String email, String instId) {
        if (!StringUtils.hasText(email) || email.indexOf('@') < 0) {
            throw new ValidationException("ORG_EMAIL_INVALID",
                    "A complete email address is required");
        }
        if (!otpRateLimiter.tryAcquire(ORG_RESOLVE_SCOPE, WebContext.getRequestIpAddress(),
                ORG_RESOLVE_MAX_LOOKUPS, ORG_RESOLVE_WINDOW_SECONDS)) {
            throw new ValidationException("ORG_RESOLVE_RATE_LIMITED",
                    "Too many organization lookups");
        }
        String requiredInstId = StringUtils.hasText(instId) ? instId : currentInstId();
        OrgDomain mapping = StringUtils.hasText(requiredInstId)
                ? orgDomainService.resolveDomain(requiredInstId, email).orElse(null)
                : null;
        if (mapping == null) {
            throw new NotFoundException("ORG_DOMAIN_NOT_FOUND",
                    "No organization matches the email domain");
        }
        Organizations organization = organizationsService.get(mapping.orgId(), requiredInstId);
        if (organization == null) {
            throw new NotFoundException("ORGANIZATION_NOT_FOUND", "Organization was not found");
        }
        return new SignViews.OrgResolution(organization.getId(), organization.getOrgName(),
                mapping.domain());
    }

    private OrgDomainRouting.Route routeOrganization(SignViews.LoginRequest request,
                                                     Authentication authentication) {
        String resolvedOrgId = resolveLoginOrgId(request.username());
        return OrgDomainRouting.route(userOrganizationId(authentication), resolvedOrgId,
                orgRoutingEnforce);
    }

    private String resolveLoginOrgId(String account) {
        if (account == null || account.indexOf('@') < 0) {
            return null;
        }
        String instId = currentInstId();
        if (!StringUtils.hasText(instId)) {
            return null;
        }
        return orgDomainService.resolveDomain(instId, account)
                .map(OrgDomain::orgId)
                .orElse(null);
    }

    private String currentInstId() {
        Institutions institution = WebContext.getInst();
        return institution == null ? null : institution.getId();
    }

    private String userOrganizationId(Authentication authentication) {
        // Providers report a failed sign-in as a null result, which must not abort the failure path.
        if (authentication == null) {
            return null;
        }
        if (authentication.getPrincipal() instanceof SignPrincipal principal
                && principal.getUserInfo() != null) {
            return principal.getUserInfo().getOrgId();
        }
        return null;
    }

    private void enforceSignInRisk(SignViews.LoginRequest request) {
        UserInfo riskUser = StringUtils.hasText(request.username())
                ? authenticationProvider.loadUserInfo(request.username(), "")
                : null;
        loginRiskService.enforceSignIn(riskUser, WebContext.getRequestIpAddress(),
                WebContext.getRequest().getHeader(HttpHeaders.USER_AGENT));
    }

    private boolean deviceTrusted(Authentication authentication) {
        if (!deviceTrustProperties.enforce()) {
            return true;
        }
        UserInfo user = principalUser(authentication);
        String deviceId = readCookie(WebContext.getRequest(), deviceTrustProperties.cookieName());
        return user != null
                && StringUtils.hasText(deviceId)
                && deviceTrustService.isTrusted(user.getInstId(), user.getId(), deviceId);
    }

    private static UserInfo principalUser(Authentication authentication) {
        // A principal without user details cannot prove the device binding, so the check fails closed.
        return authentication.getPrincipal() instanceof SignPrincipal principal
                ? principal.getUserInfo() : null;
    }

    public SignViews.Envelope<SignViews.Token> completeTwoFactor(SignViews.LoginRequest request) {
        if (!StringUtils.hasText(request.jwtToken())) {
            return SignViews.Envelope.failure("Two-factor verification is required");
        }
        boolean recoveryCodeSupplied = StringUtils.hasText(request.recoveryCode());
        if (!recoveryCodeSupplied && !StringUtils.hasText(request.otpCaptcha())) {
            return SignViews.Envelope.failure("Two-factor verification is required");
        }
        try {
            Authentication authentication = recoveryCodeSupplied
                    ? twoFactorAuthenticationProvider.doRecoveryAuthenticate(credential(request))
                    : twoFactorAuthenticationProvider.doAuthenticate(credential(request));
            return authenticated(authentication, request.remeberMe());
        } catch (AuthenticationException exception) {
            return SignViews.Envelope.failure("Two-factor authentication failed");
        }
    }

    public SignViews.Envelope<Void> sendMobileOtp(SignViews.OtpRequest request) {
        if (!authTokenService.validateJwtToken(request.state())) {
            return SignViews.Envelope.failure("Invalid login state");
        }
        String mobile = request.mobile();
        if (!StringUtils.hasText(mobile)) {
            return SignViews.Envelope.failure("Mobile number is required");
        }
        if (!otpRateLimiter.tryAcquire(MOBILE_OTP_SEND_SCOPE, mobile,
                1, MOBILE_OTP_INTERVAL_SECONDS)) {
            return SignViews.Envelope.failure("Please wait before requesting another code");
        }
        try {
            UserInfo user = authenticationProvider.loadUserInfo(mobile, "");
            if (user == null) {
                _logger.debug("Mobile verification code requested for an unknown number");
                return codeSent();
            }
            AbstractOtpAuthn otpAuthn = smsOtpAuthnService.getByInstId(user.getInstId());
            if (otpAuthn == null || !otpAuthn.produce(user)) {
                _logger.warn("No SMS provider dispatched the mobile verification code "
                        + "for institution {}", user.getInstId());
            }
        } catch (RuntimeException exception) {
            _logger.error("Failed to send the mobile verification code", exception);
        }
        return codeSent();
    }

    public SignViews.Envelope<Void> sendPasswordResetCode(
            SignViews.PasswordResetRequest request) {
        if (!authTokenService.validateJwtToken(request.state())) {
            return SignViews.Envelope.failure("Invalid login state");
        }
        String account = request.account() == null ? "" : request.account().trim();
        if (!StringUtils.hasText(account)) {
            return SignViews.Envelope.failure("Account is required");
        }
        if (!otpRateLimiter.tryAcquire(PASSWORD_RESET_SEND_SCOPE, account,
                1, PASSWORD_RESET_INTERVAL_SECONDS)) {
            return SignViews.Envelope.failure("Please wait before requesting another code");
        }
        try {
            UserInfo user = authenticationProvider.loadUserInfo(account, "");
            if (user == null) {
                _logger.debug("Password reset code requested for an unknown account");
                return codeSent();
            }
            AbstractOtpAuthn otpAuthn = smsOtpAuthnService.getByInstId(user.getInstId());
            if (otpAuthn == null || !otpAuthn.produce(user)) {
                _logger.warn("No provider dispatched the password reset code for institution {}",
                        user.getInstId());
            }
        } catch (RuntimeException exception) {
            _logger.error("Failed to send the password reset code", exception);
        }
        return codeSent();
    }

    public SignViews.Envelope<Void> resetPassword(SignViews.PasswordResetConfirm request) {
        if (!authTokenService.validateJwtToken(request.state())) {
            return SignViews.Envelope.failure("Invalid login state");
        }
        String account = request.account() == null ? "" : request.account().trim();
        if (!StringUtils.hasText(account)
                || !StringUtils.hasText(request.code())
                || !StringUtils.hasText(request.password())) {
            return SignViews.Envelope.failure(
                    "Account, verification code and password are required");
        }
        if (!request.password().equals(request.confirmPassword())) {
            return SignViews.Envelope.failure("The passwords do not match");
        }
        if (!otpRateLimiter.tryAcquire(PASSWORD_RESET_ATTEMPT_SCOPE, account,
                PASSWORD_RESET_MAX_ATTEMPTS, PASSWORD_RESET_ATTEMPT_WINDOW_SECONDS)) {
            return SignViews.Envelope.failure("Too many attempts. Please try again later");
        }
        UserInfo user = authenticationProvider.loadUserInfo(account, "");
        if (user == null) {
            return SignViews.Envelope.failure("Invalid verification code");
        }
        try {
            AbstractOtpAuthn otpAuthn = smsOtpAuthnService.getByInstId(user.getInstId());
            if (otpAuthn == null) {
                return SignViews.Envelope.failure("Password reset is not available");
            }
            UserInfo target = new UserInfo();
            target.setId(user.getId());
            target.setUsername(user.getUsername());
            if (!otpAuthn.validate(target, request.code())) {
                return SignViews.Envelope.failure("Invalid verification code");
            }
            ChangePassword changePassword = new ChangePassword(user);
            changePassword.setPassword(request.password());
            changePassword.setConfirmPassword(request.confirmPassword());
            if (!userInfoService.changePassword(changePassword, true)) {
                return SignViews.Envelope.failure(
                        "Password does not meet the policy requirements");
            }
            invalidateOtps(otpAuthn, user);
            otpRateLimiter.reset(PASSWORD_RESET_ATTEMPT_SCOPE, account);
        } catch (RuntimeException exception) {
            _logger.error("Failed to reset the password", exception);
            return SignViews.Envelope.failure("Unable to reset the password");
        }
        return SignViews.Envelope.success();
    }

    public SignViews.Envelope<String> createCongress(Authentication authentication) {
        return createCongress(authentication, CongressAudience.MANAGEMENT);
    }

    public SignViews.Envelope<String> createCongress(Authentication authentication,
                                                     CongressAudience audience) {
        if (authentication == null
                || !(authentication.getPrincipal() instanceof SignPrincipal principal)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required");
        }
        if (audience == CongressAudience.MANAGEMENT && !principal.isRoleAdministrators()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Administrator role required");
        }
        return SignViews.Envelope.success(authTokenService.createCongress(authentication, audience));
    }

    public SignViews.Envelope<SignViews.Token> trust(String ticket) {
        String username = casTrustLoginService.buildLoginUser(ticket);
        LoginCredential credential = new LoginCredential(
                username, "", ConstsLoginType.CAS);
        credential.setAuthType(ConstsLoginType.CAS);
        credential.setMessage(WebConstants.LOGIN_RESULT.SUCCESS);
        try {
            Authentication authentication = authenticationProvider.authenticateTrusted(credential);
            return authenticated(authentication);
        } catch (AuthenticationException exception) {
            return SignViews.Envelope.failure(loginFailureMessage());
        }
    }

    private SignViews.Envelope<Void> codeSent() {
        return new SignViews.Envelope<>(0, CODE_SENT_MESSAGE, null);
    }

    private void invalidateOtps(AbstractOtpAuthn otpAuthn, UserInfo user) {
        try {
            otpAuthn.getOptTokenStore().invalidateAll(user);
        } catch (RuntimeException exception) {
            _logger.warn("Failed to invalidate outstanding OTPs after a password reset",
                    exception);
        }
    }

    private SignViews.Envelope<SignViews.Token> authenticated(Authentication authentication) {
        return authenticated(authentication, null);
    }

    private SignViews.Envelope<SignViews.Token> authenticated(Authentication authentication,
                                                              String rememberMe) {
        return authenticated(authentication, rememberMe, null);
    }

    private SignViews.Envelope<SignViews.Token> authenticated(Authentication authentication,
                                                              String rememberMe,
                                                              String resolvedOrgId) {
        if (authentication == null) {
            return SignViews.Envelope.failure(loginFailureMessage());
        }
        twoFactorAuthenticationProvider.produceOtp(authentication);
        AuthJwt authJwt = authTokenService.genAuthJwt(authentication);
        boolean pendingTwoFactor = authentication.getPrincipal() instanceof SignPrincipal principal
                && principal.getTwoFactor() > 0;
        if (isRememberMe(rememberMe) && !pendingTwoFactor) {
            String token = remeberMeManager.createRemeberMe(
                    authentication, WebContext.getRequest(), WebContext.getResponse());
            if (token != null) {
                writeRememberMeCookie(token);
                authJwt.setRemeberMe("true");
            }
        }
        String orgId = resolvedOrgId == null ? userOrganizationId(authentication) : resolvedOrgId;
        if (!pendingTwoFactor) {
            accountSelectionService.register(authentication);
        }
        return SignViews.Envelope.success(viewToken(authJwt, orgId));
    }

    public SignViews.Envelope<SignViews.Token> rememberMe(HttpServletRequest request) {
        String token = readCookie(request, REMEMBER_ME_COOKIE);
        if (!StringUtils.hasText(token)) {
            return SignViews.Envelope.success();
        }
        try {
            RemeberMe rememberMe = remeberMeManager.resolve(token);
            if (rememberMe == null
                    || rememberMe.getExpirationTime() == null
                    || rememberMe.getExpirationTime().before(new Date())) {
                return SignViews.Envelope.success();
            }
            UserInfo user = StringUtils.hasText(rememberMe.getUserId())
                    ? authenticationProvider.loadUserInfoById(rememberMe.getUserId())
                    : null;
            if (user == null) {
                return SignViews.Envelope.success();
            }
            LoginCredential credential = new LoginCredential(user.getUsername(), "", AuthType.TRUSTED);
            Authentication authentication = authenticationProvider.createOnlineTicket(credential, user);
            String refreshed = remeberMeManager.updateRemeberMe(rememberMe);
            writeRememberMeCookie(refreshed);
            accountSelectionService.register(authentication);
            return SignViews.Envelope.success(viewToken(
                    authTokenService.genAuthJwt(authentication), user.getOrgId()));
        } catch (ParseException exception) {
            _logger.debug("Remember-me token could not be parsed", exception);
            return SignViews.Envelope.success();
        } catch (Exception exception) {
            _logger.error("Remember-me login failed", exception);
            throw new IllegalStateException("Remember-me login failed", exception);
        }
    }

    public void clearRememberMe(UserInfo user) {
        if (user != null) {
            removeRememberMeRecord(user.getUsername());
        } else {
            HttpServletRequest request = WebContext.getRequest();
            String token = readCookie(request, REMEMBER_ME_COOKIE);
            if (StringUtils.hasText(token)) {
                try {
                    RemeberMe rememberMe = remeberMeManager.resolve(token);
                    if (rememberMe != null && StringUtils.hasText(rememberMe.getUsername())) {
                        removeRememberMeRecord(rememberMe.getUsername());
                    }
                } catch (Exception exception) {
                    _logger.debug("Remember-me cookie could not be resolved during logout", exception);
                }
            }
        }
        HttpServletResponse response = WebContext.getResponse();
        if (response == null) {
            return;
        }
        HttpServletRequest request = WebContext.getRequest();
        ResponseCookie cookie = ResponseCookie.from(REMEMBER_ME_COOKIE, "")
                .httpOnly(true)
                .secure(request != null && request.isSecure())
                .sameSite("Lax")
                .path("/")
                .maxAge(0)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private void removeRememberMeRecord(String username) {
        try {
            remeberMeManager.remove(username);
        } catch (RuntimeException exception) {
            _logger.warn("Failed to remove the remember-me record", exception);
        }
    }

    public void forgetAccount(HttpServletRequest request) {
        HttpSession httpSession = request.getSession(false);
        Authentication authentication = httpSession == null
                ? null
                : (Authentication) httpSession.getAttribute(WebConstants.AUTHENTICATION);
        accountSelectionService.forget(request, authentication);
    }

    public void registerAccount(Authentication authentication) {
        accountSelectionService.register(authentication);
    }

    private boolean isRememberMe(String value) {
        return "true".equalsIgnoreCase(value) || "on".equalsIgnoreCase(value) || "1".equals(value);
    }

    private void writeRememberMeCookie(String token) {
        HttpServletRequest request = WebContext.getRequest();
        HttpServletResponse response = WebContext.getResponse();
        if (request == null || response == null || !StringUtils.hasText(token)) {
            return;
        }
        Integer validity = remeberMeManager.getValidity();
        ResponseCookie cookie = ResponseCookie.from(REMEMBER_ME_COOKIE, token)
                .httpOnly(true)
                .secure(request.isSecure())
                .sameSite("Lax")
                .path("/")
                .maxAge(Duration.ofDays(validity == null ? 7 : validity))
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private String readCookie(HttpServletRequest request, String name) {
        if (request == null || request.getCookies() == null) {
            return null;
        }
        for (Cookie cookie : request.getCookies()) {
            if (name.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }

    private LoginCredential credential(SignViews.LoginRequest request) {
        LoginCredential credential = new LoginCredential();
        credential.setCongress(request.congress());
        credential.setUsername(request.username());
        credential.setPassword(request.password());
        credential.setState(request.state());
        credential.setCaptcha(request.captcha());
        credential.setOtpCaptcha(request.otpCaptcha());
        credential.setRemeberMe(request.remeberMe());
        credential.setAuthType(request.authType());
        credential.setJwtToken(request.jwtToken());
        credential.setOnlineTicket(request.onlineTicket());
        credential.setProvider(request.provider());
        credential.setCode(request.code());
        credential.setMessage(request.message());
        credential.setInstId(request.instId());
        credential.setMobile(request.mobile());
        credential.setRecoveryCode(request.recoveryCode());
        if (request.grantedAuthority() != null) {
            credential.setGrantedAuthority(new ArrayList<>(
                    request.grantedAuthority().stream()
                            .map(org.springframework.security.core.authority
                                    .SimpleGrantedAuthority::new)
                            .toList()));
        }
        return credential;
    }

    public SignViews.Token viewToken(AuthJwt source, String orgId) {
        refreshTokenCookie.issue(WebContext.getResponse(), source.getRefreshToken());
        List<String> authorities = source.getAuthorities() == null
                ? List.of() : List.copyOf(source.getAuthorities());
        return new SignViews.Token(
                source.getTwoFactor(),
                source.getTicket(),
                source.getType(),
                source.getToken(),
                source.getRefreshToken(),
                source.getExpiresIn(),
                source.getRemeberMe(),
                source.getId(),
                source.getName(),
                source.getUsername(),
                source.getDisplayName(),
                source.getEmail(),
                source.getInstId(),
                source.getInstName(),
                source.getPasswordSetType(),
                authorities,
                orgId,
                organizationName(source.getInstId(), orgId));
    }

    private String organizationName(String instId, String orgId) {
        if (!StringUtils.hasText(instId) || !StringUtils.hasText(orgId)) {
            return null;
        }
        Organizations organization = organizationsService.get(orgId, instId);
        return organization == null ? null : organization.getOrgName();
    }

    private String loginFailureMessage() {
        Object message = WebContext.getAttribute(WebConstants.LOGIN_ERROR_SESSION_MESSAGE);
        return message == null ? "" : message.toString();
    }
}
