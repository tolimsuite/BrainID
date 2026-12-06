package cn.tolim.brainid.mgpt.application;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/applications/{appId}/login-branding")
public class ApplicationLoginBrandingController {

    private final ApplicationLoginBrandingService service;

    public ApplicationLoginBrandingController(ApplicationLoginBrandingService service) {
        this.service = service;
    }

    @Operation(summary = "查询应用登录品牌配置")
    @GetMapping
    public ApiEnvelope<ApplicationLoginBrandingViews.View> get(
            @PathVariable String appId,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(service.get(appId, currentUser));
    }

    @Operation(summary = "更新应用登录品牌配置")
    @PutMapping
    public ApiEnvelope<ApplicationLoginBrandingViews.View> update(
            @PathVariable String appId,
            @Valid @RequestBody ApplicationLoginBrandingViews.Update request,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(service.save(appId, request, currentUser));
    }
}