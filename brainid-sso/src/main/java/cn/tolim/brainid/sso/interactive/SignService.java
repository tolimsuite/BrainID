package cn.tolim.brainid.sso.interactive;

import cn.tolim.brainid.communal.authentication.core.LoginCredential;
import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthJwt;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.core.support.rememberme.AbstractRemeberMeManager;
import cn.tolim.brainid.communal.authentication.core.support.rememberme.RemeberMe;
import cn.tolim.brainid.communal.authentication.otp.AbstractOtpAuthn;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider.AuthType;
import cn.tolim.brainid.communal.authentication.otp.sms.SmsOtpAuthnService;
import cn.tolim.brainid.communal.data.account.entity.ChangePassword;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.authentication.provider.support.cas.CasTrustLoginService;
import cn.tolim.brainid.communal.authentication.provider.twofactor.TwoFactorAuthenticationProvider;
import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.core.constant.auth.ConstsLoginType;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.organization.entity.Institutions;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class SignService {

    private static final Logger _logger = LoggerFactory.getLogger(SignService.class);
    private static final int MOBILE_OTP_INTERVAL_SECONDS = 60;
    private static final int PASSWORD_RESET_INTERVAL_SECONDS = 60;
    private static final String REMEMBER_ME_COOKIE = "BRAINID_REMEMBER_ME";

    private final AuthTokenService authTokenService;
    private final ApplicationConfig applicationConfig;
    private final AbstractAuthenticationProvider authenticationProvider;
    private final TwoFactorAuthenticationProvider twoFactorAuthenticationProvider;
    private final CasTrustLoginService casTrustLoginService;
    private final SsoDtoMapper dtoMapper;
    private final SmsOtpAuthnService smsOtpAuthnService;
    private final AbstractRemeberMeManager remeberMeManager;
    private final UserInfoService userInfoService;
    private final Map<String, Long> mobileOtpCache = new ConcurrentHashMap<>();
    private final Map<String, Long> passwordResetCache = new ConcurrentHashMap<>();

    public SignService(AuthTokenService authTokenService,
                       ApplicationConfig applicationConfig,
                       AbstractAuthenticationProvider authenticationProvider,
                       TwoFactorAuthenticationProvider twoFactorAuthenticationProvider,
                       CasTrustLoginService casTrustLoginService,
                       SsoDtoMapper dtoMapper,
                       SmsOtpAuthnService smsOtpAuthnService,
                       AbstractRemeberMeManager remeberMeManager,
                       UserInfoService userInfoService) {
        this.authTokenService = authTokenService;
        this.applicationConfig = applicationConfig;
        this.authenticationProvider = authenticationProvider;
        this.twoFactorAuthenticationProvider = twoFactorAuthenticationProvider;
        this.casTrustLoginService = casTrustLoginService;
        this.dtoMapper = dtoMapper;
        this.smsOtpAuthnService = smsOtpAuthnService;
        this.remeberMeManager = remeberMeManager;
        this.userInfoService = userInfoService;
    }

    public SignViews.Envelope<SignViews.LoginOptions> options() {
        Institutions institution = WebContext.getInst();
        SignViews.InstitutionSummary institutionSummary = institution == null
                ? null : dtoMapper.view(institution, SignViews.InstitutionSummary.class);
        String captcha = applicationConfig.getLoginConfig().isCaptcha()
                ? applicationConfig.getLoginConfig().getCaptchaType()
                : "NONE";
        return SignViews.Envelope.success(new SignViews.LoginOptions(
                institutionSummary, captcha, authTokenService.genRandomJwt()));
    }

    public SignViews.Envelope<SignViews.Token> signIn(SignViews.LoginRequest request) {
        if (!authTokenService.validateJwtToken(request.state())) {
            return SignViews.Envelope.failure("Invalid login state");
        }
        try {
            Authentication authentication = authenticationProvider.authenticate(credential(request));
            return authenticated(authentication, request.remeberMe());
        } catch (AuthenticationException exception) {
            return SignViews.Envelope.failure(exception.getMessage());
        }
    }

    public SignViews.Envelope<SignViews.Token> completeTwoFactor(SignViews.LoginRequest request) {
        if (!StringUtils.hasText(request.jwtToken())
                || !StringUtils.hasText(request.otpCaptcha())) {
            return SignViews.Envelope.failure("Two-factor verification is required");
        }
        try {
            Authentication authentication =
                    twoFactorAuthenticationProvider.doAuthenticate(credential(request));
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
        long now = System.currentTimeMillis();
        Long lastSent = mobileOtpCache.get(mobile);
        if (lastSent != null && now - lastSent < MOBILE_OTP_INTERVAL_SECONDS * 1000L) {
            return SignViews.Envelope.failure("Please wait before requesting another code");
        }
        UserInfo user = authenticationProvider.loadUserInfo(mobile, "");
        if (user == null) {
            return SignViews.Envelope.failure("Mobile number is not registered");
        }
        try {
            if (!smsOtpAuthnService.getByInstId(user.getInstId()).produce(user)) {
                return SignViews.Envelope.failure("Unable to send the verification code");
            }
        } catch (RuntimeException exception) {
            _logger.error("Failed to send the mobile verification code", exception);
            return SignViews.Envelope.failure("Unable to send the verification code");
        }
        if (mobileOtpCache.size() > 10_000) {
            mobileOtpCache.entrySet().removeIf(
                    entry -> now - entry.getValue() >= MOBILE_OTP_INTERVAL_SECONDS * 1000L);
        }
        mobileOtpCache.put(mobile, now);
        return SignViews.Envelope.success();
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
        long now = System.currentTimeMillis();
        Long lastSent = passwordResetCache.get(account);
        if (lastSent != null && now - lastSent < PASSWORD_RESET_INTERVAL_SECONDS * 1000L) {
            return SignViews.Envelope.failure("Please wait before requesting another code");
        }
        UserInfo user = authenticationProvider.loadUserInfo(account, "");
        if (user == null) {
            return SignViews.Envelope.failure("Account is not registered");
        }
        try {
            AbstractOtpAuthn otpAuthn = smsOtpAuthnService.getByInstId(user.getInstId());
            if (otpAuthn == null || !otpAuthn.produce(user)) {
                return SignViews.Envelope.failure("Unable to send the verification code");
            }
        } catch (RuntimeException exception) {
            _logger.error("Failed to send the password reset code", exception);
            return SignViews.Envelope.failure("Unable to send the verification code");
        }
        if (passwordResetCache.size() > 10_000) {
            passwordResetCache.entrySet().removeIf(
                    entry -> now - entry.getValue() >= PASSWORD_RESET_INTERVAL_SECONDS * 1000L);
        }
        passwordResetCache.put(account, now);
        return SignViews.Envelope.success();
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
        UserInfo user = authenticationProvider.loadUserInfo(account, "");
        if (user == null) {
            return SignViews.Envelope.failure("Account is not registered");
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
        } catch (RuntimeException exception) {
            _logger.error("Failed to reset the password", exception);
            return SignViews.Envelope.failure("Unable to reset the password");
        }
        passwordResetCache.remove(account);
        return SignViews.Envelope.success();
    }

    public SignViews.Envelope<String> createCongress(Authentication authentication) {
        if (authentication == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required");
        }
        if (!(authentication.getPrincipal() instanceof SignPrincipal principal)
                || !principal.isRoleAdministrators()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Administrator role required");
        }
        return SignViews.Envelope.success(authTokenService.createCongress(authentication));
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

    private SignViews.Envelope<SignViews.Token> authenticated(Authentication authentication) {
        return authenticated(authentication, null);
    }

    private SignViews.Envelope<SignViews.Token> authenticated(Authentication authentication,
                                                              String rememberMe) {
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
        return SignViews.Envelope.success(view(authJwt));
    }

    public SignViews.Envelope<SignViews.Token> rememberMe(HttpServletRequest request) {
        String token = readCookie(request, REMEMBER_ME_COOKIE);
        if (!StringUtils.hasText(token)) {
            return SignViews.Envelope.failure("No remember-me token");
        }
        try {
            RemeberMe rememberMe = remeberMeManager.resolve(token);
            if (rememberMe == null
                    || rememberMe.getExpirationTime() == null
                    || rememberMe.getExpirationTime().before(new Date())) {
                return SignViews.Envelope.failure("Remember-me token expired");
            }
            UserInfo user = authenticationProvider.loadUserInfo(rememberMe.getUsername(), "");
            if (user == null) {
                return SignViews.Envelope.failure("User not found");
            }
            LoginCredential credential = new LoginCredential(user.getUsername(), "", AuthType.TRUSTED);
            Authentication authentication = authenticationProvider.createOnlineTicket(credential, user);
            String refreshed = remeberMeManager.updateRemeberMe(rememberMe);
            writeRememberMeCookie(refreshed);
            return SignViews.Envelope.success(view(authTokenService.genAuthJwt(authentication)));
        } catch (Exception exception) {
            _logger.error("Remember-me login failed", exception);
            return SignViews.Envelope.failure("Remember-me login failed");
        }
    }

    public void clearRememberMe(UserInfo user) {
        if (user != null) {
            try {
                remeberMeManager.remove(user.getUsername());
            } catch (RuntimeException exception) {
                _logger.warn("Failed to remove the remember-me record", exception);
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
        if (request.grantedAuthority() != null) {
            credential.setGrantedAuthority(new ArrayList<>(
                    request.grantedAuthority().stream()
                            .map(org.springframework.security.core.authority
                                    .SimpleGrantedAuthority::new)
                            .toList()));
        }
        return credential;
    }

    private SignViews.Token view(AuthJwt source) {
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
                authorities);
    }

    private String loginFailureMessage() {
        Object message = WebContext.getAttribute(WebConstants.LOGIN_ERROR_SESSION_MESSAGE);
        return message == null ? "" : message.toString();
    }
}
