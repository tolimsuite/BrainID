package cn.tolim.brainid.mgpt.application;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import cn.tolim.brainid.mgpt.support.PageResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/applications/{appId}/keys")
public class OAuthClientKeyController {

    private final OAuthClientKeyService service;

    public OAuthClientKeyController(OAuthClientKeyService service) {
        this.service = service;
    }

    @Operation(summary = "分页查询应用的 OAuth 客户端密钥")
    @GetMapping
    public ApiEnvelope<PageResult<OAuthClientKeyViews.Key>> list(
            @PathVariable String appId,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(service.list(appId, page, size, currentUser));
    }

    @Operation(summary = "创建应用的 OAuth 客户端密钥")
    @PostMapping
    public ResponseEntity<ApiEnvelope<OAuthClientKeyViews.Key>> create(
            @PathVariable String appId,
            @Valid @RequestBody OAuthClientKeyViews.Create request,
            @CurrentUser UserInfo currentUser) {
        OAuthClientKeyViews.Key created = service.create(appId, request, currentUser);
        return ResponseEntity.status(HttpStatus.CREATED)
                .location(URI.create(ApiVersion.PREFIX + "/applications/" + appId + "/keys/"
                        + created.id()))
                .body(ApiEnvelope.success(created));
    }

    @Operation(summary = "停用 OAuth 客户端密钥")
    @PostMapping("/{keyId}/disable")
    public ApiEnvelope<OAuthClientKeyViews.Key> disable(
            @PathVariable String appId,
            @PathVariable String keyId,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(service.disable(appId, keyId, currentUser));
    }

    @Operation(summary = "删除 OAuth 客户端密钥")
    @DeleteMapping("/{keyId}")
    public ResponseEntity<Void> delete(
            @PathVariable String appId,
            @PathVariable String keyId,
            @CurrentUser UserInfo currentUser) {
        service.delete(appId, keyId, currentUser);
        return ResponseEntity.noContent().build();
    }
}