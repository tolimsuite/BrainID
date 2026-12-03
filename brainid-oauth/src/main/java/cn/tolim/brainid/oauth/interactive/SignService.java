package cn.tolim.brainid.oauth.interactive;

import cn.tolim.brainid.communal.authentication.core.LoginCredential;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthJwt;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider.AuthType;
import cn.tolim.brainid.communal.authentication.provider.support.cas.CasTrustLoginService;
import cn.tolim.brainid.communal.authentication.provider.twofactor.TwoFactorAuthenticationProvider;
import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.core.constant.auth.ConstsLoginType;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.organization.entity.Institutions;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

@Service
public class SignService {

    private final AuthTokenService authTokenService;
    private final ApplicationConfig applicationConfig;
    private final AbstractAuthenticationProvider authenticationProvider;
    private final TwoFactorAuthenticationProvider twoFactorAuthenticationProvider;
    private final CasTrustLoginService casTrustLoginService;
    private final OAuthDtoMapper dtoMapper;

    public SignService(AuthTokenService authTokenService,
                       ApplicationConfig applicationConfig,
                       AbstractAuthenticationProvider authenticationProvider,
                       TwoFactorAuthenticationProvider twoFactorAuthenticationProvider,
                       CasTrustLoginService casTrustLoginService,
                       OAuthDtoMapper dtoMapper) {
        this.authTokenService = authTokenService;
        this.applicationConfig = applicationConfig;
        this.authenticationProvider = authenticationProvider;
        this.twoFactorAuthenticationProvider = twoFactorAuthenticationProvider;
        this.casTrustLoginService = casTrustLoginService;
        this.dtoMapper = dtoMapper;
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
            return authenticated(authentication);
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
            return authenticated(authentication);
        } catch (AuthenticationException exception) {
            return SignViews.Envelope.failure("Two-factor authentication failed");
        }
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
        if (authentication == null) {
            return SignViews.Envelope.failure(loginFailureMessage());
        }
        twoFactorAuthenticationProvider.produceOtp(authentication);
        return SignViews.Envelope.success(
                view(authTokenService.genAuthJwt(authentication)));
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
