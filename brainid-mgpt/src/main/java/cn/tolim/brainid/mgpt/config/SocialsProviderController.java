package cn.tolim.brainid.mgpt.config;

import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/config/socialsprovider")
public class SocialsProviderController {

    private final ConfigurationApplicationService service;

    public SocialsProviderController(ConfigurationApplicationService service) {
        this.service = service;
    }

    @Operation(summary = "分页查询社交登录提供商")
    @GetMapping(value = "/fetch", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<PageResult<ConfigurationViews.SocialProvider>> fetch(
            @ModelAttribute SocialProviderQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(service.socialProviders(query, currentUser));
    }

    @Operation(summary = "检查社交登录提供商是否存在")
    @GetMapping(value = "/query", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> query(
            @ModelAttribute SocialProviderQuery query,
            @CurrentUser UserInfo currentUser) {
        service.hasSocialProvider(query, currentUser);
        return ApiEnvelope.success();
    }

    @Operation(summary = "获取社交登录提供商详情")
    @GetMapping(value = "/get/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<ConfigurationViews.SocialProvider> get(
            @PathVariable String id,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(service.socialProvider(id, currentUser));
    }

    @Operation(summary = "新增社交登录提供商")
    @PostMapping(value = "/add", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> add(
            @Valid @RequestBody ConfigurationViews.SocialProvider request,
            @CurrentUser UserInfo currentUser) {
        service.createSocialProvider(request, currentUser);
        return ApiEnvelope.success();
    }

    @Operation(summary = "更新社交登录提供商")
    @PutMapping(value = "/update", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> update(
            @Valid @RequestBody ConfigurationViews.SocialProvider request,
            @CurrentUser UserInfo currentUser) {
        service.updateSocialProvider(request, currentUser);
        return ApiEnvelope.success();
    }

    @Operation(summary = "删除社交登录提供商")
    @DeleteMapping(value = "/delete", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> delete(
            @RequestParam List<String> ids,
            @CurrentUser UserInfo currentUser) {
        service.deleteSocialProviders(ids, currentUser);
        return ApiEnvelope.success();
    }
}