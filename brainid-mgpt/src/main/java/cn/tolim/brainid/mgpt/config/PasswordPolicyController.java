package cn.tolim.brainid.mgpt.config;

import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/config/passwordpolicy")
public class PasswordPolicyController {

    private final ConfigurationApplicationService service;

    public PasswordPolicyController(ConfigurationApplicationService service) {
        this.service = service;
    }

    @Operation(summary = "获取密码策略")
    @GetMapping(value = "/get", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<ConfigurationViews.PasswordPolicy> get(
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(service.passwordPolicy(currentUser).orElse(null));
    }

    @Operation(summary = "更新密码策略")
    @PutMapping(value = "/update", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> update(
            @Valid @RequestBody ConfigurationViews.PasswordPolicy request,
            @CurrentUser UserInfo currentUser) {
        service.updatePasswordPolicy(request, currentUser);
        return ApiEnvelope.success();
    }
}