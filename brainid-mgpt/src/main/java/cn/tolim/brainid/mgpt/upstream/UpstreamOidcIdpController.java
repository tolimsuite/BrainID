package cn.tolim.brainid.mgpt.upstream;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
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
@RequestMapping("/upstream-idps/oidc")
public class UpstreamOidcIdpController {

    private final UpstreamOidcIdpApplicationService service;

    public UpstreamOidcIdpController(UpstreamOidcIdpApplicationService service) {
        this.service = service;
    }

    @Operation(summary = "分页查询上游 OIDC 身份源")
    @GetMapping
    public UpstreamOidcViews.IdpPage page(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @CurrentUser UserInfo currentUser) {
        return service.page(page, size, currentUser);
    }

    @Operation(summary = "查询上游 OIDC 身份源详情")
    @GetMapping("/{id}")
    public UpstreamOidcViews.IdpView get(
            @PathVariable String id,
            @CurrentUser UserInfo currentUser) {
        return service.get(id, currentUser);
    }

    @Operation(summary = "创建上游 OIDC 身份源")
    @PostMapping
    public ResponseEntity<UpstreamOidcViews.IdpView> create(
            @Valid @RequestBody UpstreamOidcViews.IdpRequest request,
            @CurrentUser UserInfo currentUser) {
        UpstreamOidcViews.IdpView created = service.create(request, currentUser);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @Operation(summary = "更新上游 OIDC 身份源")
    @PutMapping("/{id}")
    public UpstreamOidcViews.IdpView update(
            @PathVariable String id,
            @Valid @RequestBody UpstreamOidcViews.IdpRequest request,
            @CurrentUser UserInfo currentUser) {
        return service.update(id, request, currentUser);
    }

    @Operation(summary = "删除上游 OIDC 身份源")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable String id,
            @CurrentUser UserInfo currentUser) {
        service.delete(id, currentUser);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "探测 OIDC 提供方发现文档")
    @PostMapping("/discovery")
    public UpstreamOidcViews.DiscoveryResult discovery(
            @Valid @RequestBody UpstreamOidcViews.DiscoveryRequest request) {
        return service.discover(request);
    }
}