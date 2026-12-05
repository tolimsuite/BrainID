package cn.tolim.brainid.mgpt.login;

import cn.tolim.brainid.mgpt.config.InstitutionView;
import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import cn.tolim.brainid.communal.authentication.core.LoginCredential;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthJwt;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.core.jwt.CongressAudience;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider;
import cn.tolim.brainid.communal.authentication.provider.twofactor.TwoFactorAuthenticationProvider;
import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.core.constant.auth.ConstsRoles;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.organization.entity.Institutions;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class LoginApplicationService {

    private static final Set<String> PUBLIC_AUTH_TYPES =
            Set.of("normal", "mobile", "scancode", "app");

    private final AuthTokenService authTokenService;
    private final ApplicationConfig applicationConfig;
    private final AbstractAuthenticationProvider authenticationProvider;
    private final TwoFactorAuthenticationProvider twoFactorAuthenticationProvider;
    private final AdminDtoMapper dtoMapper;

    public LoginApplicationService(AuthTokenService authTokenService,
                                    ApplicationConfig applicationConfig,
                                    AbstractAuthenticationProvider authenticationProvider,
                                    TwoFactorAuthenticationProvider twoFactorAuthenticationProvider,
                                    AdminDtoMapper dtoMapper) {
        this.authTokenService = authTokenService;
        this.applicationConfig = applicationConfig;
        this.authenticationProvider = authenticationProvider;
        this.twoFactorAuthenticationProvider = twoFactorAuthenticationProvider;
        this.dtoMapper = dtoMapper;
    }

    public ApiEnvelope<LoginViews.LoginOptions> options() {
        Institutions institution = WebContext.getInst();
        InstitutionView institutionView = institution == null
                ? null : dtoMapper.view(institution, InstitutionView.class);
        String captcha = applicationConfig.getLoginConfig().isCaptcha()
                ? applicationConfig.getLoginConfig().getCaptchaType()
                : "NONE";
        return ApiEnvelope.success(new LoginViews.LoginOptions(
                institutionView, captcha, authTokenService.genRandomJwt()));
    }

    public ApiEnvelope<LoginViews.AuthToken> signIn(LoginViews.LoginRequest request) {
        String authType = request.authType() == null
                ? "" : request.authType().trim().toLowerCase(Locale.ROOT);
        if (!PUBLIC_AUTH_TYPES.contains(authType)) {
            return ApiEnvelope.failure("Authentication type is not allowed");
        }
        if (!authTokenService.validateJwtToken(request.state())) {
            return ApiEnvelope.failure("Invalid login state");
        }
        try {
            Authentication authentication =
                    authenticationProvider.authenticate(credential(request, authType));
            if (authentication == null) {
                return ApiEnvelope.failure(loginFailureMessage());
            }
            if (applicationConfig.getLoginConfig().isMfa()) {
                twoFactorAuthenticationProvider.produceOtp(authentication);
            }
            return ApiEnvelope.success(view(authTokenService.genAuthJwt(authentication)));
        } catch (AuthenticationException exception) {
            return ApiEnvelope.failure(exception.getMessage());
        }
    }

    public ApiEnvelope<LoginViews.AuthToken> mfa(LoginViews.LoginRequest request) {
        if (!applicationConfig.getLoginConfig().isMfa()) {
            return ApiEnvelope.failure("MFA is not enabled");
        }
        if (request.jwtToken() == null || request.jwtToken().isBlank()
                || request.otpCaptcha() == null || request.otpCaptcha().isBlank()) {
            return ApiEnvelope.failure("Two-factor verification is required");
        }
        try {
            Authentication authentication =
                    twoFactorAuthenticationProvider.doAuthenticate(credential(request, "normal"));
            if (authentication == null) {
                return ApiEnvelope.failure("Two-factor authentication failed");
            }
            return ApiEnvelope.success(view(authTokenService.genAuthJwt(authentication)));
        } catch (AuthenticationException exception) {
            return ApiEnvelope.failure("Two-factor authentication failed");
        }
    }

    public ApiEnvelope<LoginViews.AuthToken> congress(String congress) {
        return congress(congress, CongressAudience.MANAGEMENT);
    }

    public ApiEnvelope<LoginViews.AuthToken> congress(String congress,
                                                      CongressAudience audience) {
        AuthJwt authJwt = authTokenService.consumeCongress(congress, audience);
        if (authJwt == null) {
            return ApiEnvelope.failure("Congress ticket is invalid or expired");
        }
        List<String> authorities = authJwt.getAuthorities() == null
                ? List.of() : authJwt.getAuthorities();
        if (audience == CongressAudience.MANAGEMENT
                && !authorities.contains(ConstsRoles.ROLE_ADMINISTRATORS.getAuthority())) {
            return ApiEnvelope.failure("Administrator role required");
        }
        return ApiEnvelope.success(view(authJwt));
    }

    private LoginCredential credential(LoginViews.LoginRequest request, String authType) {
        LoginCredential credential = new LoginCredential();
        credential.setCongress(request.congress());
        credential.setUsername(request.username());
        credential.setPassword(request.password());
        credential.setState(request.state());
        credential.setCaptcha(request.captcha());
        credential.setOtpCaptcha(request.otpCaptcha());
        credential.setRemeberMe(request.remeberMe());
        credential.setAuthType(authType);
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

    private LoginViews.AuthToken view(AuthJwt source) {
        List<String> authorities = source.getAuthorities() == null
                ? List.of() : List.copyOf(source.getAuthorities());
        return new LoginViews.AuthToken(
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
