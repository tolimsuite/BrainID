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
@RequestMapping("/config/smsprovider")
public class SmsProviderController {

    private final ConfigurationApplicationService service;

    public SmsProviderController(ConfigurationApplicationService service) {
        this.service = service;
    }

    @Operation(summary = "获取短信提供商配置")
    @GetMapping(value = "/get", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<ConfigurationViews.SmsProvider> get(
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(service.smsProvider(currentUser).orElse(null));
    }

    @Operation(summary = "更新短信提供商配置")
    @PutMapping(value = "/update", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> update(
            @Valid @RequestBody ConfigurationViews.SmsProvider request,
            @CurrentUser UserInfo currentUser) {
        service.updateSmsProvider(request, currentUser);
        return ApiEnvelope.success();
    }
}