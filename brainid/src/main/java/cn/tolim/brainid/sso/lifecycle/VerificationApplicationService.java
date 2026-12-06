package cn.tolim.brainid.sso.lifecycle;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VerificationApplicationService {

    private final UserInfoService userInfoService;
    private final VerificationCodeService verificationCodeService;
    private final VerificationDeliveryService deliveryService;

    public VerificationApplicationService(UserInfoService userInfoService,
                                          VerificationCodeService verificationCodeService,
                                          VerificationDeliveryService deliveryService) {
        this.userInfoService = userInfoService;
        this.verificationCodeService = verificationCodeService;
        this.deliveryService = deliveryService;
    }

    @Transactional
    public LifecycleViews.CodeIssued sendEmailCode(UserInfo currentUser) {
        UserInfo user = requireUser(currentUser);
        String email = user.getEmail();
        if (StringUtils.isBlank(email)) {
            throw new ValidationException("VERIFICATION_EMAIL_MISSING",
                    "The account has no email address to verify");
        }
        VerificationCodeService.IssuedCode issued = verificationCodeService.issue(
                user.getInstId(), user.getId(), VerificationChannel.EMAIL, email);
        deliveryService.sendEmail(displayName(user), email, issued.code());
        return new LifecycleViews.CodeIssued(issued.expires(),
                VerificationCodeService.RESEND_INTERVAL_SECONDS);
    }

    @Transactional
    public LifecycleViews.CodeIssued sendMobileCode(UserInfo currentUser) {
        UserInfo user = requireUser(currentUser);
        String mobile = user.getMobile();
        if (StringUtils.isBlank(mobile)) {
            throw new ValidationException("VERIFICATION_MOBILE_MISSING",
                    "The account has no mobile number to verify");
        }
        VerificationCodeService.IssuedCode issued = verificationCodeService.issue(
                user.getInstId(), user.getId(), VerificationChannel.MOBILE, mobile);
        deliveryService.sendMobile(user.getInstId(), mobile, issued.code());
        return new LifecycleViews.CodeIssued(issued.expires(),
                VerificationCodeService.RESEND_INTERVAL_SECONDS);
    }

    @Transactional
    public LifecycleViews.VerificationState verifyEmail(UserInfo currentUser, String code) {
        UserInfo user = requireUser(currentUser);
        String email = user.getEmail();
        if (StringUtils.isBlank(email)) {
            throw new ValidationException("VERIFICATION_EMAIL_MISSING",
                    "The account has no email address to verify");
        }
        verificationCodeService.verify(user.getId(), VerificationChannel.EMAIL, code);
        UserInfo update = new UserInfo();
        update.setId(user.getId());
        update.setEmailVerified(1);
        if (!userInfoService.updateEmail(update)) {
            throw new IllegalStateException(
                    "Email verification could not be saved for user " + user.getId());
        }
        return new LifecycleViews.VerificationState(
                VerificationChannel.EMAIL.name(), maskEmail(email), true);
    }

    @Transactional
    public LifecycleViews.VerificationState verifyMobile(UserInfo currentUser, String code) {
        UserInfo user = requireUser(currentUser);
        String mobile = user.getMobile();
        if (StringUtils.isBlank(mobile)) {
            throw new ValidationException("VERIFICATION_MOBILE_MISSING",
                    "The account has no mobile number to verify");
        }
        verificationCodeService.verify(user.getId(), VerificationChannel.MOBILE, code);
        UserInfo update = new UserInfo();
        update.setId(user.getId());
        update.setMobileVerified(1);
        if (!userInfoService.updateMobile(update)) {
            throw new IllegalStateException(
                    "Mobile verification could not be saved for user " + user.getId());
        }
        return new LifecycleViews.VerificationState(
                VerificationChannel.MOBILE.name(), maskMobile(mobile), true);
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

    private static String maskEmail(String email) {
        int at = email.indexOf('@');
        if (at <= 0) {
            return "***";
        }
        return email.charAt(0) + "***" + email.substring(at);
    }

    private static String maskMobile(String mobile) {
        if (mobile.length() < 8) {
            return "***";
        }
        return mobile.substring(0, 3) + "****" + mobile.substring(mobile.length() - 4);
    }
}