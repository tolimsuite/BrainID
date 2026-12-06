package cn.tolim.brainid.sso.passwordless;

import cn.tolim.brainid.communal.authentication.otp.AbstractOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.MailOtpAuthnService;
import cn.tolim.brainid.communal.authentication.otp.ratelimit.OtpRateLimiter;
import cn.tolim.brainid.communal.authentication.provider.impl.NormalAuthenticationProvider;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.sso.interactive.SignViews;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Locale;

@Service
public class EmailOtpService {

    static final String ACCEPTED_MESSAGE =
            "If the account exists, a verification code has been sent";

    private static final Logger _logger = LoggerFactory.getLogger(EmailOtpService.class);
    private static final String SEND_SCOPE = "passwordless_email_otp_send";
    private static final String SEND_IP_SCOPE = "passwordless_email_otp_send_ip";
    private static final String VERIFY_SCOPE = "passwordless_email_otp_verify";
    private static final int RESEND_INTERVAL_SECONDS = 60;
    private static final int MAX_SENDS_PER_IP = 10;
    private static final int SEND_IP_WINDOW_SECONDS = 600;
    private static final int MAX_VERIFY_ATTEMPTS = 10;
    private static final int VERIFY_WINDOW_SECONDS = 300;

    private final NormalAuthenticationProvider authenticationProvider;
    private final MailOtpAuthnService mailOtpAuthnService;
    private final PasswordlessSessionService sessionService;
    private final OtpRateLimiter otpRateLimiter;

    public EmailOtpService(NormalAuthenticationProvider authenticationProvider,
                           MailOtpAuthnService mailOtpAuthnService,
                           PasswordlessSessionService sessionService,
                           OtpRateLimiter otpRateLimiter) {
        this.authenticationProvider = authenticationProvider;
        this.mailOtpAuthnService = mailOtpAuthnService;
        this.sessionService = sessionService;
        this.otpRateLimiter = otpRateLimiter;
    }

    public void send(String account, String clientIp) {
        String identifier = normalize(account);
        if (!otpRateLimiter.tryAcquire(SEND_SCOPE, identifier, 1, RESEND_INTERVAL_SECONDS)) {
            throw new ValidationException("PASSWORDLESS_RATE_LIMITED",
                    "Please wait before requesting another code");
        }
        if (!otpRateLimiter.tryAcquire(SEND_IP_SCOPE, clientIp, MAX_SENDS_PER_IP,
                SEND_IP_WINDOW_SECONDS)) {
            throw new ValidationException("PASSWORDLESS_RATE_LIMITED",
                    "Too many verification codes were requested");
        }
        UserInfo user = authenticationProvider.loadUserInfo(identifier, "");
        if (user == null || !StringUtils.hasText(user.getEmail())) {
            _logger.debug("Email OTP requested for an unknown account or an account without email");
            return;
        }
        try {
            AbstractOtpAuthn otpAuthn = mailOtpAuthnService.getMailOtpAuthn(user.getInstId());
            if (!otpAuthn.produce(user)) {
                _logger.warn("No email provider dispatched the verification code for institution {}",
                        user.getInstId());
            }
        } catch (RuntimeException exception) {
            // Delivery failures must not reveal whether the account exists.
            _logger.warn("Email OTP delivery failed for user {}", user.getId(), exception);
        }
    }

    public SignViews.Token verify(String account, String code) {
        String identifier = normalize(account);
        if (!otpRateLimiter.tryAcquire(VERIFY_SCOPE, identifier, MAX_VERIFY_ATTEMPTS,
                VERIFY_WINDOW_SECONDS)) {
            throw new ValidationException("PASSWORDLESS_RATE_LIMITED",
                    "Too many verification attempts, please try again later");
        }
        UserInfo user = authenticationProvider.loadUserInfo(identifier, "");
        if (user == null) {
            throw invalidCode();
        }
        UserInfo target = new UserInfo();
        target.setId(user.getId());
        target.setUsername(user.getUsername());
        AbstractOtpAuthn otpAuthn = mailOtpAuthnService.getMailOtpAuthn(user.getInstId());
        if (!otpAuthn.validate(target, code)) {
            throw invalidCode();
        }
        otpRateLimiter.reset(VERIFY_SCOPE, identifier);
        return sessionService.establishAndView(user);
    }

    private static String normalize(String account) {
        String trimmed = account.trim();
        return trimmed.indexOf('@') > 0 ? trimmed.toLowerCase(Locale.ROOT) : trimmed;
    }

    private static ValidationException invalidCode() {
        return new ValidationException("PASSWORDLESS_CODE_INVALID",
                "The verification code is invalid");
    }
}