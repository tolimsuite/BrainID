package cn.tolim.brainid.sso.lifecycle;

import cn.tolim.brainid.communal.authentication.otp.ratelimit.OtpRateLimiter;
import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.account.entity.ChangePassword;
import cn.tolim.brainid.communal.data.account.service.PasswordPolicyValidatorService;
import cn.tolim.brainid.communal.data.account.service.impl.PasswordPolicyValidatorServiceImpl;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.lifecycle.Invitation;
import cn.tolim.brainid.communal.data.lifecycle.InvitationService;
import cn.tolim.brainid.communal.data.lifecycle.InvitationTokens;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InvitationAcceptanceService {

    private static final String VALIDATE_SCOPE = "invitation_validate";
    private static final String ACCEPT_SCOPE = "invitation_accept";

    private final InvitationService invitationService;
    private final OrganizationsService organizationsService;
    private final UserInfoService userInfoService;
    private final PasswordPolicyValidatorService passwordPolicyValidatorService;
    private final OtpRateLimiter otpRateLimiter;

    public InvitationAcceptanceService(InvitationService invitationService,
                                       OrganizationsService organizationsService,
                                       UserInfoService userInfoService,
                                       PasswordPolicyValidatorService passwordPolicyValidatorService,
                                       OtpRateLimiter otpRateLimiter) {
        this.invitationService = invitationService;
        this.organizationsService = organizationsService;
        this.userInfoService = userInfoService;
        this.passwordPolicyValidatorService = passwordPolicyValidatorService;
        this.otpRateLimiter = otpRateLimiter;
    }

    public LifecycleViews.InvitationValidation validate(String token, String clientIp) {
        if (!otpRateLimiter.tryAcquire(VALIDATE_SCOPE, clientIp, 30, 60)) {
            throw new ValidationException("INVITATION_RATE_LIMITED",
                    "Too many invitation checks, please try again later");
        }
        return invitationService.findByToken(token)
                .filter(invitationService::isUsable)
                .map(invitation -> new LifecycleViews.InvitationValidation(
                        invitation.email(),
                        invitation.orgId(),
                        organizationName(invitation),
                        invitation.expires(),
                        true))
                .orElseGet(() -> new LifecycleViews.InvitationValidation(
                        null, null, null, null, false));
    }

    @Transactional
    public LifecycleViews.AcceptedAccount accept(LifecycleViews.InvitationAcceptance request,
                                                 String clientIp) {
        String attemptKey = clientIp + ":" + InvitationTokens.sha256Hex(request.token());
        if (!otpRateLimiter.tryAcquire(ACCEPT_SCOPE, attemptKey, 10, 300)) {
            throw new ValidationException("INVITATION_RATE_LIMITED",
                    "Too many invitation attempts, please try again later");
        }
        Invitation invitation = invitationService.claim(request.token());
        assertPasswordPolicy(invitation, request.password());
        if (userInfoService.findByUsernameAndInstId(invitation.email(), invitation.instId())
                != null) {
            throw new ConflictException("USER_ALREADY_EXISTS",
                    "An account already exists for " + invitation.email());
        }
        UserInfo user = newUser(invitation, request);
        try {
            if (!userInfoService.insert(user)) {
                throw new ValidationException("USER_CREATE_FAILED",
                        "The account could not be created");
            }
        } catch (DuplicateKeyException exception) {
            throw new ConflictException("USER_ALREADY_EXISTS",
                    "An account already exists for " + invitation.email(), exception);
        }
        otpRateLimiter.reset(ACCEPT_SCOPE, attemptKey);
        return new LifecycleViews.AcceptedAccount(
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getDisplayName(),
                user.getOrgId());
    }

    private void assertPasswordPolicy(Invitation invitation, String password) {
        ChangePassword changePassword = new ChangePassword(invitation.email(), password);
        changePassword.setConfirmPassword(password);
        changePassword.setInstId(invitation.instId());
        if (!passwordPolicyValidatorService.validator(changePassword)) {
            Object policyResult = WebContext.getAttribute(
                    PasswordPolicyValidatorServiceImpl.PASSWORD_POLICY_VALIDATE_RESULT);
            String message = policyResult == null || policyResult.toString().isBlank()
                    ? "The password does not meet the password policy"
                    : policyResult.toString();
            throw new ValidationException("PASSWORD_POLICY_VIOLATION", message);
        }
    }

    private UserInfo newUser(Invitation invitation, LifecycleViews.InvitationAcceptance request) {
        UserInfo user = new UserInfo();
        user.setId(WebContext.genId());
        user.setUsername(invitation.email());
        user.setEmail(invitation.email());
        user.setEmailVerified(1);
        user.setOrgId(invitation.orgId());
        user.setDisplayName(StringUtils.isBlank(request.displayName())
                ? localPart(invitation.email()) : request.displayName());
        user.setPassword(request.password());
        user.setStatus(ConstsStatus.ACTIVE);
        user.setInstId(invitation.instId());
        return user;
    }

    private String organizationName(Invitation invitation) {
        if (invitation.orgId() == null) {
            return null;
        }
        Organizations organization =
                organizationsService.get(invitation.orgId(), invitation.instId());
        return organization == null ? null : organization.getOrgName();
    }

    private static String localPart(String email) {
        int at = email.indexOf('@');
        return at > 0 ? email.substring(0, at) : email;
    }
}