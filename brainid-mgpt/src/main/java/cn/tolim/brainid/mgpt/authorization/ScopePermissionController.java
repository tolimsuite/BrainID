package cn.tolim.brainid.mgpt.authorization;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/oauth-scopes")
public class ScopePermissionController {

    private final ScopePermissionApplicationService service;

    public ScopePermissionController(ScopePermissionApplicationService service) {
        this.service = service;
    }

    @Operation(summary = "分页查询 Scope 权限映射")
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public AuthorizationPage<ScopePermissionViews.ScopePermissionView> mappings(
            @RequestParam(required = false) String appId,
            @RequestParam(required = false) String scope,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @CurrentUser UserInfo currentUser) {
        return service.mappings(appId, scope, page, size, currentUser);
    }

    @Operation(summary = "新增 Scope 权限映射")
    @PostMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ScopePermissionViews.ScopePermissionView> create(
            @Valid @RequestBody ScopePermissionViews.ScopePermissionCreateRequest request,
            @CurrentUser UserInfo currentUser) {
        ScopePermissionViews.ScopePermissionView created = service.create(request, currentUser);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @Operation(summary = "整体替换单个 Scope 的权限映射")
    @PutMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public AuthorizationPage<ScopePermissionViews.ScopePermissionView> replace(
            @Valid @RequestBody ScopePermissionViews.ScopeMappingReplaceRequest request,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @CurrentUser UserInfo currentUser) {
        return service.replace(request, page, size, currentUser);
    }

    @Operation(summary = "删除 Scope 权限映射")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id,
                                       @CurrentUser UserInfo currentUser) {
        service.delete(id, currentUser);
        return ResponseEntity.noContent().build();
    }
}