package cn.tolim.brainid.sso.uc;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.account.entity.ChangePassword;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.account.service.impl.PasswordPolicyValidatorServiceImpl;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "UC个人中心")
@RestController
@RequestMapping(ApiVersion.PREFIX + "/uc/password")
public class UcPasswordController {

    private final UserInfoService userInfoService;

    public UcPasswordController(UserInfoService userInfoService) {
        this.userInfoService = userInfoService;
    }

    @Operation(summary = "修改密码", operationId = "ucPasswordChange")
    @PostMapping
    public void change(@Valid @RequestBody UcViews.PasswordChange request,
                       @CurrentUser UserInfo currentUser) {
        if (!request.newPassword().equals(request.confirmPassword())) {
            throw new ValidationException("PASSWORD_CONFIRM_MISMATCH",
                    "The new password and its confirmation do not match");
        }
        ChangePassword changePassword = new ChangePassword(currentUser);
        changePassword.setOldPassword(request.oldPassword());
        changePassword.setPassword(request.newPassword());
        changePassword.setConfirmPassword(request.confirmPassword());
        if (!userInfoService.changePassword(changePassword)) {
            Object policyMessage = WebContext.getAttribute(
                    PasswordPolicyValidatorServiceImpl.PASSWORD_POLICY_VALIDATE_RESULT);
            String message = policyMessage == null || policyMessage.toString().isBlank()
                    ? "The current password is incorrect or the new password does not "
                            + "meet the password policy"
                    : policyMessage.toString();
            throw new ValidationException("PASSWORD_CHANGE_FAILED", message);
        }
    }
}