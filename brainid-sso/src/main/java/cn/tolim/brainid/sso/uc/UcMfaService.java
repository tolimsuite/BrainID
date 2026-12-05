package cn.tolim.brainid.sso.uc;

import cn.tolim.brainid.communal.authentication.otp.algorithm.OtpKeyUriFormat;
import cn.tolim.brainid.communal.authentication.otp.algorithm.OtpSecret;
import cn.tolim.brainid.communal.authentication.otp.impl.HotpOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.impl.TimeBasedOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.ratelimit.OtpRateLimiter;
import cn.tolim.brainid.communal.core.constant.auth.ConstsTwoFactor;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.codec.Base32Utils;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.recovery.RecoveryCodeService;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class UcMfaService {

    private static final String TOTP_CRYPTO = "HmacSHA1";
    private static final long TOTP_FIRST_COUNTER_VALUE = 0L;
    private static final String TOTP_FIRST_COUNTER = "0";
    private static final String TOTP_BIND_SCOPE = "uc_mfa_bind";
    private static final int TOTP_BIND_LIMIT = 10;
    private static final int TOTP_BIND_WINDOW_SECONDS = 300;
    private static final String HOTP_URI_TYPE = "hotp";
    private static final String HOTP_CRYPTO = "HmacSHA1";
    private static final long HOTP_FIRST_COUNTER_VALUE = 0L;
    private static final String HOTP_FIRST_COUNTER = "0";
    private static final String HOTP_NEXT_COUNTER = "1";
    private static final String HOTP_BIND_SCOPE = "uc_mfa_hotp_bind";
    private static final int HOTP_BIND_LIMIT = 10;
    private static final int HOTP_BIND_WINDOW_SECONDS = 300;
    private static final String REAUTH_SCOPE = "uc_mfa_reauth";
    private static final int REAUTH_LIMIT = 5;
    private static final int REAUTH_WINDOW_SECONDS = 300;
    private static final String RECOVERY_GENERATE_SCOPE = "uc_mfa_recovery_generate";
    private static final int RECOVERY_GENERATE_LIMIT = 5;
    private static final int RECOVERY_GENERATE_WINDOW_SECONDS = 3600;
    private static final List<String> BASE_SUPPORTED_METHODS =
            List.of("TOTP", "HOTP", "RECOVERY");

    private final UserInfoService userInfoService;
    private final OtpKeyUriFormat otpKeyUriFormat;
    private final TimeBasedOtpAuthn timeBasedOtpAuthn;
    private final HotpOtpAuthn hotpOtpAuthn;
    private final PasswordReciprocal passwordReciprocal;
    private final PasswordEncoder passwordEncoder;
    private final OtpRateLimiter otpRateLimiter;
    private final RecoveryCodeService recoveryCodeService;

    public UcMfaService(UserInfoService userInfoService,
                        OtpKeyUriFormat otpKeyUriFormat,
                        TimeBasedOtpAuthn timeBasedOtpAuthn,
                        HotpOtpAuthn hotpOtpAuthn,
                        PasswordReciprocal passwordReciprocal,
                        @Qualifier("passwordEncoder") PasswordEncoder passwordEncoder,
                        OtpRateLimiter otpRateLimiter,
                        RecoveryCodeService recoveryCodeService) {
        this.userInfoService = userInfoService;
        this.otpKeyUriFormat = otpKeyUriFormat;
        this.timeBasedOtpAuthn = timeBasedOtpAuthn;
        this.hotpOtpAuthn = hotpOtpAuthn;
        this.passwordReciprocal = passwordReciprocal;
        this.passwordEncoder = passwordEncoder;
        this.otpRateLimiter = otpRateLimiter;
        this.recoveryCodeService = recoveryCodeService;
    }

    public UcViews.MfaStatus status(UserInfo currentUser) {
        UserInfo user = requireUser(currentUser);
        boolean secretPresent = StringUtils.isNotBlank(user.getSharedSecret());
        // The column default keeps sharedcounter at '0', so the type decides HOTP.
        boolean hotpEnabled = secretPresent
                && StringUtils.isNotBlank(user.getSharedCounter())
                && user.getAuthnType() == ConstsTwoFactor.HOTP;
        boolean totpEnabled = secretPresent && !hotpEnabled;
        int recoveryRemaining = recoveryCodeService.remaining(user.getId());
        return new UcViews.MfaStatus(
                totpEnabled,
                otpKeyUriFormat.getDigits(),
                otpKeyUriFormat.getPeriod(),
                otpKeyUriFormat.getIssuer(),
                hotpEnabled,
                recoveryRemaining,
                supportedMethods(user.getAuthnType()));
    }

    public UcViews.MfaSetup generateTotp(UserInfo currentUser) {
        UserInfo user = requireUser(currentUser);
        String secret = Base32Utils.encode(OtpSecret.generate(TOTP_CRYPTO));
        OtpKeyUriFormat uri = new OtpKeyUriFormat(
                TOTP_CRYPTO,
                otpKeyUriFormat.getType(),
                secret,
                otpKeyUriFormat.getIssuer(),
                otpKeyUriFormat.getDomain(),
                otpKeyUriFormat.getDigits(),
                TOTP_FIRST_COUNTER_VALUE,
                otpKeyUriFormat.getPeriod(),
                user.getUsername());
        return new UcViews.MfaSetup(secret, uri.format(user.getUsername()));
    }

    @Transactional
    public void bindTotp(UserInfo currentUser, String pendingSecret, UcViews.MfaBind request) {
        requireReauthentication(currentUser, request.password());
        if (StringUtils.isBlank(pendingSecret)) {
            throw new ValidationException("MFA_SETUP_REQUIRED",
                    "Generate a new authenticator secret before verifying a code");
        }
        if (!pendingSecret.equals(request.secret())) {
            throw new ValidationException("MFA_SECRET_MISMATCH",
                    "The verification request does not match the generated secret");
        }
        if (!otpRateLimiter.tryAcquire(TOTP_BIND_SCOPE, currentUser.getId(),
                TOTP_BIND_LIMIT, TOTP_BIND_WINDOW_SECONDS)) {
            throw new ValidationException("MFA_BIND_RATE_LIMITED",
                    "Too many verification attempts. Please try again later");
        }
        String encodedSecret = passwordReciprocal.encode(pendingSecret);
        if (!timeBasedOtpAuthn.validate(encodedSecret, request.code())) {
            throw new ValidationException("MFA_CODE_INVALID",
                    "The verification code is invalid");
        }
        UserInfo update = new UserInfo();
        update.setId(currentUser.getId());
        update.setSharedSecret(encodedSecret);
        update.setSharedCounter(TOTP_FIRST_COUNTER);
        update.setAuthnType(ConstsTwoFactor.TOTP);
        if (!userInfoService.updateSharedSecret(update)) {
            throw new IllegalStateException(
                    "Two-factor secret could not be saved for user " + currentUser.getId());
        }
        if (!userInfoService.updateAuthnType(update)) {
            throw new IllegalStateException(
                    "Two-factor authentication type could not be enabled for user "
                            + currentUser.getId());
        }
        otpRateLimiter.reset(TOTP_BIND_SCOPE, currentUser.getId());
        otpRateLimiter.reset(REAUTH_SCOPE, currentUser.getId());
    }

    @Transactional
    public void unbindTotp(UserInfo currentUser, String password) {
        requireReauthentication(currentUser, password);
        UserInfo user = requireUser(currentUser);
        if (user.getAuthnType() == ConstsTwoFactor.HOTP) {
            throw new ValidationException("MFA_TOTP_NOT_ENABLED",
                    "HOTP is the active second factor for this user");
        }
        clearSecondFactor(user);
        otpRateLimiter.reset(REAUTH_SCOPE, user.getId());
    }

    public UcViews.MfaHotpSetup generateHotp(UserInfo currentUser) {
        UserInfo user = requireUser(currentUser);
        String secret = Base32Utils.encode(OtpSecret.generate(HOTP_CRYPTO));
        OtpKeyUriFormat uri = new OtpKeyUriFormat(
                HOTP_CRYPTO,
                HOTP_URI_TYPE,
                secret,
                otpKeyUriFormat.getIssuer(),
                otpKeyUriFormat.getDomain(),
                otpKeyUriFormat.getDigits(),
                HOTP_FIRST_COUNTER_VALUE,
                otpKeyUriFormat.getPeriod(),
                user.getUsername());
        return new UcViews.MfaHotpSetup(
                secret, uri.format(user.getUsername()), HOTP_FIRST_COUNTER_VALUE);
    }

    @Transactional
    public void bindHotp(UserInfo currentUser, String pendingSecret, UcViews.MfaBind request) {
        requireReauthentication(currentUser, request.password());
        if (StringUtils.isBlank(pendingSecret)) {
            throw new ValidationException("MFA_SETUP_REQUIRED",
                    "Generate a new HOTP secret before verifying a code");
        }
        if (!pendingSecret.equals(request.secret())) {
            throw new ValidationException("MFA_SECRET_MISMATCH",
                    "The verification request does not match the generated secret");
        }
        if (!otpRateLimiter.tryAcquire(HOTP_BIND_SCOPE, currentUser.getId(),
                HOTP_BIND_LIMIT, HOTP_BIND_WINDOW_SECONDS)) {
            throw new ValidationException("MFA_BIND_RATE_LIMITED",
                    "Too many verification attempts. Please try again later");
        }
        String encodedSecret = passwordReciprocal.encode(pendingSecret);
        UserInfo probe = new UserInfo();
        probe.setId(currentUser.getId());
        probe.setSharedSecret(encodedSecret);
        probe.setSharedCounter(HOTP_FIRST_COUNTER);
        if (!hotpOtpAuthn.validate(probe, request.code())) {
            throw new ValidationException("MFA_CODE_INVALID",
                    "The verification code is invalid");
        }
        UserInfo update = new UserInfo();
        update.setId(currentUser.getId());
        update.setSharedSecret(encodedSecret);
        update.setSharedCounter(HOTP_NEXT_COUNTER);
        update.setAuthnType(ConstsTwoFactor.HOTP);
        if (!userInfoService.updateSharedSecret(update)) {
            throw new IllegalStateException(
                    "HOTP secret could not be saved for user " + currentUser.getId());
        }
        if (!userInfoService.updateAuthnType(update)) {
            throw new IllegalStateException(
                    "HOTP authentication type could not be enabled for user " + currentUser.getId());
        }
        otpRateLimiter.reset(HOTP_BIND_SCOPE, currentUser.getId());
        otpRateLimiter.reset(REAUTH_SCOPE, currentUser.getId());
    }

    @Transactional
    public void unbindHotp(UserInfo currentUser, String password) {
        requireReauthentication(currentUser, password);
        UserInfo user = requireUser(currentUser);
        if (user.getAuthnType() != ConstsTwoFactor.HOTP) {
            throw new ValidationException("MFA_HOTP_NOT_ENABLED",
                    "HOTP is not the active second factor for this user");
        }
        clearSecondFactor(user);
        otpRateLimiter.reset(REAUTH_SCOPE, user.getId());
    }

    public UcViews.RecoveryStatus recoveryStatus(UserInfo currentUser) {
        UserInfo user = requireUser(currentUser);
        return new UcViews.RecoveryStatus(recoveryCodeService.remaining(user.getId()));
    }

    @Transactional
    public UcViews.RecoveryCodes generateRecoveryCodes(UserInfo currentUser) {
        UserInfo user = requireUser(currentUser);
        if (!otpRateLimiter.tryAcquire(RECOVERY_GENERATE_SCOPE, user.getId(),
                RECOVERY_GENERATE_LIMIT, RECOVERY_GENERATE_WINDOW_SECONDS)) {
            throw new ValidationException("MFA_RECOVERY_RATE_LIMITED",
                    "Too many recovery code requests. Please try again later");
        }
        List<String> codes = recoveryCodeService.generate(
                user, RecoveryCodeService.DEFAULT_CODE_COUNT);
        return new UcViews.RecoveryCodes(codes);
    }

    @Transactional
    public void revokeRecoveryCodes(UserInfo currentUser) {
        UserInfo user = requireUser(currentUser);
        recoveryCodeService.revokeAll(user);
        otpRateLimiter.reset(RECOVERY_GENERATE_SCOPE, user.getId());
    }

    private void requireReauthentication(UserInfo currentUser, String password) {
        UserInfo user = requireUser(currentUser);
        if (!otpRateLimiter.tryAcquire(REAUTH_SCOPE, user.getId(),
                REAUTH_LIMIT, REAUTH_WINDOW_SECONDS)) {
            throw new ValidationException("MFA_REAUTH_RATE_LIMITED",
                    "Too many password verification attempts. Please try again later");
        }
        if (StringUtils.isBlank(user.getPassword())
                || !passwordEncoder.matches(password, user.getPassword())) {
            throw new ValidationException("MFA_REAUTH_FAILED",
                    "The current password is incorrect");
        }
    }

    private void clearSecondFactor(UserInfo user) {
        UserInfo update = new UserInfo();
        update.setId(user.getId());
        update.setSharedSecret("");
        update.setSharedCounter(TOTP_FIRST_COUNTER);
        update.setAuthnType(ConstsTwoFactor.NONE);
        if (!userInfoService.updateSharedSecret(update)) {
            throw new IllegalStateException(
                    "Two-factor secret could not be cleared for user " + user.getId());
        }
        if (!userInfoService.updateAuthnType(update)) {
            throw new IllegalStateException(
                    "Two-factor authentication type could not be cleared for user " + user.getId());
        }
    }

    private List<String> supportedMethods(int authnType) {
        List<String> supported = new ArrayList<>(BASE_SUPPORTED_METHODS);
        if (authnType == ConstsTwoFactor.RSA_OTP) {
            supported.add("RSA");
        }
        if (authnType == ConstsTwoFactor.CAP_OTP) {
            supported.add("CAP");
        }
        return List.copyOf(supported);
    }

    private UserInfo requireUser(UserInfo currentUser) {
        UserInfo user = userInfoService.get(currentUser.getId());
        if (user == null) {
            throw new NotFoundException("USER_NOT_FOUND",
                    "User was not found: " + currentUser.getId());
        }
        return user;
    }
}