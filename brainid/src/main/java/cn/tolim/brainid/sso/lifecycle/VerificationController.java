package cn.tolim.brainid.sso.lifecycle;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "UC个人中心")
@RestController
@RequestMapping(ApiVersion.PREFIX + "/uc/verification")
public class VerificationController {

    private final VerificationApplicationService service;

    public VerificationController(VerificationApplicationService service) {
        this.service = service;
    }

    @Operation(summary = "发送邮箱验证码", operationId = "ucVerificationEmailSend")
    @PostMapping("/email/send")
    public LifecycleViews.CodeIssued sendEmailCode(@CurrentUser UserInfo currentUser) {
        return service.sendEmailCode(currentUser);
    }

    @Operation(summary = "校验邮箱验证码", operationId = "ucVerificationEmailVerify")
    @PostMapping("/email/verify")
    public LifecycleViews.VerificationState verifyEmail(
            @Valid @RequestBody LifecycleViews.CodeVerification request,
            @CurrentUser UserInfo currentUser) {
        return service.verifyEmail(currentUser, request.code());
    }

    @Operation(summary = "发送手机验证码", operationId = "ucVerificationMobileSend")
    @PostMapping("/mobile/send")
    public LifecycleViews.CodeIssued sendMobileCode(@CurrentUser UserInfo currentUser) {
        return service.sendMobileCode(currentUser);
    }

    @Operation(summary = "校验手机验证码", operationId = "ucVerificationMobileVerify")
    @PostMapping("/mobile/verify")
    public LifecycleViews.VerificationState verifyMobile(
            @Valid @RequestBody LifecycleViews.CodeVerification request,
            @CurrentUser UserInfo currentUser) {
        return service.verifyMobile(currentUser, request.code());
    }
}