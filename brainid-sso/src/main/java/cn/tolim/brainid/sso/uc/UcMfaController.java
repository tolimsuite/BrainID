package cn.tolim.brainid.sso.uc;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.authentication.otp.algorithm.OtpKeyUriFormat;
import cn.tolim.brainid.communal.authentication.otp.algorithm.OtpSecret;
import cn.tolim.brainid.communal.authentication.otp.impl.TimeBasedOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.ratelimit.OtpRateLimiter;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.codec.Base32Utils;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "UC个人中心")
@RestController
@RequestMapping(ApiVersion.PREFIX + "/uc/mfa")
public class UcMfaController {

    private static final String BIND_SCOPE = "uc_mfa_bind";
    private static final String PENDING_SECRET_ATTRIBUTE = "brainid.uc.mfa.pending-secret";

    private final UserInfoService userInfoService;
    private final OtpKeyUriFormat otpKeyUriFormat;
    private final TimeBasedOtpAuthn timeBasedOtpAuthn;
    private final PasswordReciprocal passwordReciprocal;
    private final OtpRateLimiter otpRateLimiter;

    public UcMfaController(UserInfoService userInfoService,
                           OtpKeyUriFormat otpKeyUriFormat,
                           TimeBasedOtpAuthn timeBasedOtpAuthn,
                           PasswordReciprocal passwordReciprocal,
                           OtpRateLimiter otpRateLimiter) {
        this.userInfoService = userInfoService;
        this.otpKeyUriFormat = otpKeyUriFormat;
        this.timeBasedOtpAuthn = timeBasedOtpAuthn;
        this.passwordReciprocal = passwordReciprocal;
        this.otpRateLimiter = otpRateLimiter;
    }

    @Operation(summary = "双因素认证状态", operationId = "ucMfaStatus")
    @GetMapping
    public UcViews.MfaStatus status(@CurrentUser UserInfo currentUser) {
        UserInfo user = requireUser(currentUser);
        return new UcViews.MfaStatus(
                StringUtils.isNotBlank(user.getSharedSecret()),
                otpKeyUriFormat.getDigits(),
                otpKeyUriFormat.getPeriod(),
                otpKeyUriFormat.getIssuer());
    }

    @Operation(summary = "生成TOTP密钥", operationId = "ucMfaTotpGenerate")
    @PostMapping("/totp/generate")
    public UcViews.MfaSetup generate(HttpServletRequest request,
                                     @CurrentUser UserInfo currentUser) {
        String secret = Base32Utils.encode(OtpSecret.generate("HmacSHA1"));
        request.getSession(true).setAttribute(PENDING_SECRET_ATTRIBUTE, secret);
        OtpKeyUriFormat uri = new OtpKeyUriFormat(
                "HmacSHA1",
                otpKeyUriFormat.getType(),
                secret,
                otpKeyUriFormat.getIssuer(),
                otpKeyUriFormat.getDomain(),
                otpKeyUriFormat.getDigits(),
                0L,
                otpKeyUriFormat.getPeriod(),
                currentUser.getUsername());
        return new UcViews.MfaSetup(secret, uri.format(currentUser.getUsername()));
    }

    @Operation(summary = "绑定TOTP", operationId = "ucMfaTotpBind")
    @PostMapping("/totp/bind")
    public void bind(@Valid @RequestBody UcViews.MfaBind request,
                     HttpServletRequest httpRequest,
                     @CurrentUser UserInfo currentUser) {
        Object pending = httpRequest.getSession(true).getAttribute(PENDING_SECRET_ATTRIBUTE);
        if (!(pending instanceof String pendingSecret) || pendingSecret.isBlank()) {
            throw new ValidationException("MFA_SETUP_REQUIRED",
                    "Generate a new authenticator secret before verifying a code");
        }
        if (!pendingSecret.equals(request.secret())) {
            throw new ValidationException("MFA_SECRET_MISMATCH",
                    "The verification request does not match the generated secret");
        }
        if (!otpRateLimiter.tryAcquire(BIND_SCOPE, currentUser.getId(), 10, 300)) {
            throw new ValidationException("MFA_BIND_RATE_LIMITED",
                    "Too many verification attempts. Please try again later");
        }
        String encodedSecret = passwordReciprocal.encode(pendingSecret);
        if (!timeBasedOtpAuthn.validate(encodedSecret, request.code())) {
            throw new ValidationException("MFA_CODE_INVALID",
                    "The verification code is invalid");
        }
        UserInfo user = new UserInfo();
        user.setId(currentUser.getId());
        user.setSharedSecret(encodedSecret);
        if (!userInfoService.updateSharedSecret(user)) {
            throw new IllegalStateException(
                    "Two-factor secret could not be saved for user " + currentUser.getId());
        }
        otpRateLimiter.reset(BIND_SCOPE, currentUser.getId());
        httpRequest.getSession(true).removeAttribute(PENDING_SECRET_ATTRIBUTE);
    }

    @Operation(summary = "解绑TOTP", operationId = "ucMfaTotpUnbind")
    @DeleteMapping("/totp")
    public ResponseEntity<Void> unbind(@CurrentUser UserInfo currentUser) {
        UserInfo user = new UserInfo();
        user.setId(currentUser.getId());
        user.setSharedSecret("");
        if (!userInfoService.updateSharedSecret(user)) {
            throw new IllegalStateException(
                    "Two-factor secret could not be cleared for user " + currentUser.getId());
        }
        return ResponseEntity.noContent().build();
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