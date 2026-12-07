package cn.tolim.brainid.uc;

import cn.tolim.brainid.communal.authentication.otp.ratelimit.OtpRateLimiter;
import cn.tolim.brainid.communal.authentication.otp.sms.SmsOtpAuthnService;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.lifecycle.VerificationChannel;
import cn.tolim.brainid.lifecycle.VerificationCodeService;
import cn.tolim.brainid.lifecycle.VerificationDeliveryService;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

@Service
public class UcContactService {

    private static final String REAUTH_SCOPE = "uc_contact_change_reauth";
    private static final int REAUTH_LIMIT = 5;
    private static final int REAUTH_WINDOW_SECONDS = 300;
    private static final Pattern EMAIL_FORMAT =
            Pattern.compile("^[^@\\s]+@[^@\\s.]+(\\.[^@\\s.]+)+$");
    private static final Pattern MOBILE_FORMAT = Pattern.compile("^\\+?[1-9]\\d{5,19}$");

    private final UserInfoService userInfoService;
    private final VerificationCodeService verificationCodeService;
    private final VerificationDeliveryService deliveryService;
    private final PasswordEncoder passwordEncoder;
    private final OtpRateLimiter otpRateLimiter;
    private final SmsOtpAuthnService smsOtpAuthnService;

    public UcContactService(UserInfoService userInfoService,
                            VerificationCodeService verificationCodeService,
                            VerificationDeliveryService deliveryService,
                            @Qualifier("passwordEncoder") PasswordEncoder passwordEncoder,
                            OtpRateLimiter otpRateLimiter,
                            SmsOtpAuthnService smsOtpAuthnService) {
        this.userInfoService = userInfoService;
        this.verificationCodeService = verificationCodeService;
        this.deliveryService = deliveryService;
        this.passwordEncoder = passwordEncoder;
        this.otpRateLimiter = otpRateLimiter;
        this.smsOtpAuthnService = smsOtpAuthnService;
    }

    @Transactional
    public UcViews.ContactChallenge sendEmailCode(UserInfo currentUser,
                                                  UcViews.EmailChange request) {
        UserInfo user = requireUser(currentUser);
        requirePassword(user, request.password());
        String destination = emailDestination(user, request.value());
        ensureUnused(user, destination);
        VerificationCodeService.IssuedCode issued = verificationCodeService.issueChange(
                user.getInstId(), user.getId(), VerificationChannel.EMAIL, destination);
        deliveryService.sendEmail(displayName(user), destination, issued.code());
        return challenge(destination, issued);
    }

    @Transactional
    public UcViews.Profile confirmEmail(UserInfo currentUser,
                                        UcViews.EmailChangeConfirm request) {
        UserInfo user = requireUser(currentUser);
        requirePassword(user, request.password());
        String destination = emailDestination(user, request.value());
        ensureUnused(user, destination);
        verificationCodeService.verifyChange(user.getId(), VerificationChannel.EMAIL, destination,
                request.code());
        UserInfo update = new UserInfo();
        update.setId(user.getId());
        update.setEmail(destination);
        update.setEmailVerified(1);
        if (!userInfoService.updateEmail(update)) {
            throw new IllegalStateException(
                    "Email change could not be saved for user " + user.getId());
        }
        return view(requireUser(currentUser));
    }

    @Transactional
    public UcViews.ContactChallenge sendMobileCode(UserInfo currentUser,
                                                   UcViews.MobileChange request) {
        UserInfo user = requireUser(currentUser);
        requirePassword(user, request.password());
        String destination = mobileDestination(user, request.value());
        ensureUnused(user, destination);
        VerificationCodeService.IssuedCode issued = verificationCodeService.issueChange(
                user.getInstId(), user.getId(), VerificationChannel.MOBILE, destination);
        deliveryService.sendMobile(user.getInstId(), destination, issued.code());
        return challenge(destination, issued);
    }

    @Transactional
    public UcViews.Profile confirmMobile(UserInfo currentUser,
                                         UcViews.MobileChangeConfirm request) {
        UserInfo user = requireUser(currentUser);
        requirePassword(user, request.password());
        String destination = mobileDestination(user, request.value());
        ensureUnused(user, destination);
        verificationCodeService.verifyChange(user.getId(), VerificationChannel.MOBILE, destination,
                request.code());
        UserInfo update = new UserInfo();
        update.setId(user.getId());
        update.setMobile(destination);
        update.setMobileVerified(1);
        if (!userInfoService.updateMobile(update)) {
            throw new IllegalStateException(
                    "Mobile change could not be saved for user " + user.getId());
        }
        return view(requireUser(currentUser));
    }

    private void requirePassword(UserInfo user, String password) {
        if (!otpRateLimiter.tryAcquire(REAUTH_SCOPE, user.getId(), REAUTH_LIMIT,
                REAUTH_WINDOW_SECONDS)) {
            throw new ValidationException("UC_CONTACT_REAUTH_RATE_LIMITED",
                    "Too many password verification attempts. Please try again later");
        }
        if (StringUtils.isBlank(user.getPassword())
                || !passwordEncoder.matches(password, user.getPassword())) {
            throw new ValidationException("UC_CONTACT_REAUTH_FAILED",
                    "The current password is incorrect");
        }
        // A successful reauthentication clears the window so only failures count toward the limit.
        otpRateLimiter.reset(REAUTH_SCOPE, user.getId());
    }

    private static String emailDestination(UserInfo user, String value) {
        String destination = value.trim().toLowerCase(Locale.ROOT);
        if (!EMAIL_FORMAT.matcher(destination).matches()) {
            throw new ValidationException("UC_CONTACT_EMAIL_INVALID",
                    "The email address is not valid");
        }
        if (destination.equalsIgnoreCase(StringUtils.trimToEmpty(user.getEmail()))) {
            throw new ValidationException("UC_CONTACT_EMAIL_UNCHANGED",
                    "The email address is already set on this account");
        }
        return destination;
    }

    private static String mobileDestination(UserInfo user, String value) {
        String destination = value.trim();
        if (!MOBILE_FORMAT.matcher(destination).matches()) {
            throw new ValidationException("UC_CONTACT_MOBILE_INVALID",
                    "The mobile number is not valid");
        }
        if (destination.equals(StringUtils.trimToEmpty(user.getMobile()))) {
            throw new ValidationException("UC_CONTACT_MOBILE_UNCHANGED",
                    "The mobile number is already set on this account");
        }
        return destination;
    }

    private void ensureUnused(UserInfo user, String destination) {
        UserInfo owner = userInfoService.findByEmailMobileAndInstId(destination, user.getInstId());
        if (owner != null && !Objects.equals(owner.getId(), user.getId())) {
            throw new ConflictException("UC_CONTACT_IN_USE",
                    "The contact address is already used by another account");
        }
    }

    private static UcViews.ContactChallenge challenge(
            String destination, VerificationCodeService.IssuedCode issued) {
        return new UcViews.ContactChallenge(destination, issued.expires(),
                VerificationCodeService.RESEND_INTERVAL_SECONDS);
    }

    private UcViews.Profile view(UserInfo user) {
        return UcViews.Profile.from(user, smsOtpAuthnService.isAvailable(user.getInstId()));
    }

    private UserInfo requireUser(UserInfo currentUser) {
        UserInfo user = userInfoService.get(currentUser.getId());
        if (user == null) {
            throw new NotFoundException("USER_NOT_FOUND",
                    "User was not found: " + currentUser.getId());
        }
        return user;
    }

    private static String displayName(UserInfo user) {
        return StringUtils.isBlank(user.getDisplayName())
                ? user.getUsername() : user.getDisplayName();
    }
}