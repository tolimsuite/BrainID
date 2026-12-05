package cn.tolim.brainid.communal.authentication.provider.twofactor;

import cn.tolim.brainid.communal.authentication.core.LoginCredential;
import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.core.realm.AbstractAuthenticationRealm;
import cn.tolim.brainid.communal.authentication.core.session.Session;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.authentication.core.web.AuthorizationUtils;
import cn.tolim.brainid.communal.authentication.otp.MailOtpAuthnService;
import cn.tolim.brainid.communal.authentication.otp.ratelimit.OtpRateLimiter;
import cn.tolim.brainid.communal.authentication.otp.sms.SmsOtpAuthnService;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider;
import cn.tolim.brainid.communal.core.constant.auth.ConstsLoginType;
import cn.tolim.brainid.communal.core.constant.auth.ConstsTwoFactor;
import cn.tolim.brainid.communal.crypto.constant.ConstsJwt;
import cn.tolim.brainid.communal.data.account.service.LoginService;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.recovery.RecoveryCodeService;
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
    private static final String RECOVERY_ATTEMPT_SCOPE = "mfa_recovery_attempt";
    private static final int RECOVERY_ATTEMPT_LIMIT = 5;
    private static final int RECOVERY_ATTEMPT_WINDOW_SECONDS = 300;
    private static final String CODE_ATTEMPT_SCOPE = "mfa_code_attempt";
    private static final int CODE_ATTEMPT_LIMIT = 5;
    private static final int CODE_ATTEMPT_WINDOW_SECONDS = 300;

    Map<String, AbstractAuthenticationProvider> twoFactorProvider = new HashMap<>();
    private final MailOtpAuthnService mailOtpAuthnService;
    private final SmsOtpAuthnService smsOtpAuthnService;
    private final RecoveryCodeService recoveryCodeService;
    private final OtpRateLimiter otpRateLimiter;

    public TwoFactorAuthenticationProvider(
            AbstractAuthenticationRealm authenticationRealm,
            SessionManager sessionManager,
            LoginService loginService,
            AuthTokenService authTokenService,
            MailOtpAuthnService mailOtpAuthnService,
            SmsOtpAuthnService smsOtpAuthnService,
            RecoveryCodeService recoveryCodeService,
            OtpRateLimiter otpRateLimiter) {
        this.authenticationRealm = authenticationRealm;
        this.sessionManager = sessionManager;
        this.authTokenService = authTokenService;
        this.mailOtpAuthnService = mailOtpAuthnService;
        this.smsOtpAuthnService = smsOtpAuthnService;
        this.recoveryCodeService = recoveryCodeService;
        this.otpRateLimiter = otpRateLimiter;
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
        PendingTwoFactor pending = resolvePending(credential);
        String attemptKey = pending.user().getId() + ":" + pending.sessionId();
        if (!otpRateLimiter.tryAcquire(CODE_ATTEMPT_SCOPE, attemptKey,
                CODE_ATTEMPT_LIMIT, CODE_ATTEMPT_WINDOW_SECONDS)) {
            throw new BadCredentialsException("Two-factor authentication failed");
        }
        AbstractAuthenticationProvider provider = twoFactorProvider.get(pending.twoFactor() + "");
        if (provider == null) {
            throw new BadCredentialsException("Two-factor authentication failed");
        }
        Authentication twoFactorAuth = provider.doTwoFactorAuthenticate(credential, pending.user());
        if (twoFactorAuth == null) {
            throw new BadCredentialsException("Two-factor authentication failed");
        }
        otpRateLimiter.reset(CODE_ATTEMPT_SCOPE, attemptKey);
        return complete(pending, loginType(pending.twoFactor()));
    }

    public Authentication doRecoveryAuthenticate(LoginCredential credential) {
        PendingTwoFactor pending = resolvePending(credential);
        UserInfo user = pending.user();
        if (!otpRateLimiter.tryAcquire(RECOVERY_ATTEMPT_SCOPE, user.getId(),
                RECOVERY_ATTEMPT_LIMIT, RECOVERY_ATTEMPT_WINDOW_SECONDS)) {
            throw new BadCredentialsException("Two-factor authentication failed");
        }
        if (!recoveryCodeService.verifyAndConsume(user, credential.getRecoveryCode())) {
            throw new BadCredentialsException("Two-factor authentication failed");
        }
        otpRateLimiter.reset(RECOVERY_ATTEMPT_SCOPE, user.getId());
        return complete(pending, ConstsLoginType.TwoFactor.TWO_FACTOR_RECOVERY);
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
            case ConstsTwoFactor.TOTP, ConstsTwoFactor.HOTP,
                 ConstsTwoFactor.RSA_OTP, ConstsTwoFactor.CAP_OTP -> true;
            default -> false;
        };
        if (!produced) {
            throw new IllegalStateException("Unable to deliver the two-factor authentication code");
        }
        return true;
    }

    private PendingTwoFactor resolvePending(LoginCredential credential) {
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
        if (session == null
                || !(session.getAuthentication().getPrincipal() instanceof SignPrincipal principal)) {
            throw new BadCredentialsException("Two-factor authentication failed");
        }
        if (!userId.equals(principal.getUserInfo().getId())) {
            throw new BadCredentialsException("Two-factor authentication failed");
        }
        UserInfo user = authenticationRealm.loadUserInfoById(userId);
        if (user == null) {
            throw new BadCredentialsException("Two-factor authentication failed");
        }
        return new PendingTwoFactor(sessionId, session, principal, user);
    }

    private Authentication complete(PendingTwoFactor pending, String loginType) {
        pending.principal().clearTwoFactor();
        sessionManager.create(pending.sessionId(), pending.session());
        sessionManager.removeTwoFactor(pending.sessionId());
        AuthorizationUtils.setAuthentication(pending.session().getAuthentication());
        authenticationRealm.insertLoginHistory(pending.user(),
                loginType,
                "",
                "xe00000004",
                WebConstants.LOGIN_RESULT.SUCCESS);
        return pending.session().getAuthentication();
    }

    private String loginType(int twoFactor) {
        return switch (twoFactor) {
            case ConstsTwoFactor.EMAIL -> ConstsLoginType.TwoFactor.TWO_FACTOR_EMAIL;
            case ConstsTwoFactor.SMS -> ConstsLoginType.TwoFactor.TWO_FACTOR_MOBILE;
            case ConstsTwoFactor.HOTP -> ConstsLoginType.TwoFactor.TWO_FACTOR_HOTP;
            case ConstsTwoFactor.RSA_OTP -> ConstsLoginType.TwoFactor.TWO_FACTOR_RSA;
            case ConstsTwoFactor.CAP_OTP -> ConstsLoginType.TwoFactor.TWO_FACTOR_CAP;
            default -> ConstsLoginType.TwoFactor.TWO_FACTOR_TOTP;
        };
    }

    private record PendingTwoFactor(String sessionId, Session session,
                                    SignPrincipal principal, UserInfo user) {
        int twoFactor() {
            return principal.getTwoFactor();
        }
    }
}