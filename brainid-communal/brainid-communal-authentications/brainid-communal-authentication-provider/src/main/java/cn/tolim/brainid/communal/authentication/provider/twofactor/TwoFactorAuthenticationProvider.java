package cn.tolim.brainid.communal.authentication.provider.twofactor;

import cn.tolim.brainid.communal.authentication.core.LoginCredential;
import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.core.realm.AbstractAuthenticationRealm;
import cn.tolim.brainid.communal.authentication.core.session.Session;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.authentication.core.web.AuthorizationUtils;
import cn.tolim.brainid.communal.authentication.otp.MailOtpAuthnService;
import cn.tolim.brainid.communal.authentication.otp.sms.SmsOtpAuthnService;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider;
import cn.tolim.brainid.communal.core.constant.auth.ConstsLoginType;
import cn.tolim.brainid.communal.core.constant.auth.ConstsTwoFactor;
import cn.tolim.brainid.communal.crypto.constant.ConstsJwt;
import cn.tolim.brainid.communal.data.account.service.LoginService;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import com.nimbusds.jwt.JWTClaimsSet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;

import java.text.ParseException;
import java.util.HashMap;
import java.util.Map;

public class TwoFactorAuthenticationProvider extends AbstractAuthenticationProvider {
    private static final Logger logger = LoggerFactory.getLogger(TwoFactorAuthenticationProvider.class);

    Map<String, AbstractAuthenticationProvider> twoFactorProvider = new HashMap<>();
    private final MailOtpAuthnService mailOtpAuthnService;
    private final SmsOtpAuthnService smsOtpAuthnService;

    public TwoFactorAuthenticationProvider(
            AbstractAuthenticationRealm authenticationRealm,
            SessionManager sessionManager,
            LoginService loginService,
            AuthTokenService authTokenService,
            MailOtpAuthnService mailOtpAuthnService,
            SmsOtpAuthnService smsOtpAuthnService) {
        this.authenticationRealm = authenticationRealm;
        this.sessionManager = sessionManager;
        this.authTokenService = authTokenService;
        this.mailOtpAuthnService = mailOtpAuthnService;
        this.smsOtpAuthnService = smsOtpAuthnService;
    }

    @Override
    public String getProviderName() {
        return "twoFactor" + PROVIDER_SUFFIX;
    }

    public void addProvider(int twoFactor, AbstractAuthenticationProvider provider) {
        twoFactorProvider.put(twoFactor + "", provider);
    }

    @Override
    public Authentication doAuthenticate(LoginCredential credential) {
        emptyOtpCaptchaValid(credential.getOtpCaptcha());
        JWTClaimsSet claim;
        try {
            claim = authTokenService.resolve(credential.getJwtToken());
        } catch (ParseException e) {
            throw new BadCredentialsException("Two-factor authentication failed", e);
        }
        if (!authTokenService.validateJwtToken(credential.getJwtToken())) {
            throw new BadCredentialsException("Two-factor authentication failed");
        }
        String sessionId = claim.getJWTID();
        Object userIdClaim = claim.getClaim(ConstsJwt.USER_ID);
        if (sessionId == null || userIdClaim == null) {
            throw new BadCredentialsException("Two-factor authentication failed");
        }
        String userId = userIdClaim.toString();
        Session session = sessionManager.getTwoFactor(sessionId);
        if (session == null || !(session.getAuthentication().getPrincipal() instanceof SignPrincipal principal)) {
            throw new BadCredentialsException("Two-factor authentication failed");
        }
        if (!userId.equals(principal.getUserInfo().getId())) {
            throw new BadCredentialsException("Two-factor authentication failed");
        }
        String loginType = switch (principal.getTwoFactor()) {
            case ConstsTwoFactor.EMAIL -> ConstsLoginType.TwoFactor.TWO_FACTOR_EMAIL;
            case ConstsTwoFactor.SMS -> ConstsLoginType.TwoFactor.TWO_FACTOR_MOBILE;
            default -> ConstsLoginType.TwoFactor.TWO_FACTOR_TOTP;
        };
        AbstractAuthenticationProvider provider = twoFactorProvider.get(principal.getTwoFactor() + "");
        if (provider == null) {
            throw new BadCredentialsException("Two-factor authentication failed");
        }
        UserInfo user = authenticationRealm.loadUserInfoById(userId);
        if (user == null) {
            throw new BadCredentialsException("Two-factor authentication failed");
        }
        Authentication twoFactorAuth = provider.doTwoFactorAuthenticate(credential, user);
        if (twoFactorAuth == null) {
            throw new BadCredentialsException("Two-factor authentication failed");
        }
        principal.clearTwoFactor();
        sessionManager.create(sessionId, session);
        sessionManager.removeTwoFactor(sessionId);
        AuthorizationUtils.setAuthentication(session.getAuthentication());
        authenticationRealm.insertLoginHistory(user,
                loginType,
                "",
                "xe00000004",
                WebConstants.LOGIN_RESULT.SUCCESS);
        return session.getAuthentication();
    }

    public boolean produceOtp(Authentication authentication) {
        if (authentication == null
                || !(authentication.getPrincipal() instanceof SignPrincipal principal)
                || principal.getTwoFactor() == ConstsTwoFactor.NONE) {
            return false;
        }
        UserInfo user = principal.getUserInfo();
        boolean produced = switch (principal.getTwoFactor()) {
            case ConstsTwoFactor.EMAIL ->
                    mailOtpAuthnService.getMailOtpAuthn(user.getInstId()).produce(user);
            case ConstsTwoFactor.SMS ->
                    smsOtpAuthnService.getByInstId(user.getInstId()).produce(user);
            case ConstsTwoFactor.TOTP -> true;
            default -> false;
        };
        if (!produced) {
            throw new IllegalStateException("Unable to deliver the two-factor authentication code");
        }
        return true;
    }

}
