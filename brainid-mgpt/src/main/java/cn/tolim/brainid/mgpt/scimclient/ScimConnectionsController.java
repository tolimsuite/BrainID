package cn.tolim.brainid.mgpt.scimclient;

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
@RequestMapping("/config/scim-connections")
public class ScimConnectionsController {

    private final ScimConnectionApplicationService service;

    public ScimConnectionsController(ScimConnectionApplicationService service) {
        this.service = service;
    }

    @Operation(summary = "分页查询 SCIM 连接")
    @GetMapping
    public ScimConnectionViews.ScimConnectionPage fetch(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @CurrentUser UserInfo currentUser) {
        return service.connections(page, size, currentUser);
    }

    @Operation(summary = "查询 SCIM 连接详情")
    @GetMapping("/{id}")
    public ScimConnectionViews.ScimConnectionView get(
            @PathVariable String id,
            @CurrentUser UserInfo currentUser) {
        return service.connection(id, currentUser);
    }

    @Operation(summary = "创建 SCIM 连接")
    @PostMapping
    public ResponseEntity<ScimConnectionViews.ScimConnectionView> create(
            @Valid @RequestBody ScimConnectionViews.ScimConnectionRequest request,
            @CurrentUser UserInfo currentUser) {
        ScimConnectionViews.ScimConnectionView created = service.create(request, currentUser);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @Operation(summary = "更新 SCIM 连接")
    @PutMapping("/{id}")
    public ScimConnectionViews.ScimConnectionView update(
            @PathVariable String id,
            @Valid @RequestBody ScimConnectionViews.ScimConnectionRequest request,
            @CurrentUser UserInfo currentUser) {
        return service.update(id, request, currentUser);
    }

    @Operation(summary = "删除 SCIM 连接")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable String id,
            @CurrentUser UserInfo currentUser) {
        service.delete(id, currentUser);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "测试 SCIM 连接")
    @PostMapping("/{id}/test")
    public ScimConnectionViews.ScimTestResult test(
            @PathVariable String id,
            @CurrentUser UserInfo currentUser) {
        return service.test(id, currentUser);
    }

    @Operation(summary = "触发 SCIM 连接同步指定资源")
    @PostMapping("/{id}/run")
    public ScimConnectionViews.ScimRunResponse run(
            @PathVariable String id,
            @RequestParam String resource,
            @CurrentUser UserInfo currentUser) {
        return service.run(id, resource, currentUser);
    }

    @Operation(summary = "分页查询 SCIM 连接同步日志")
    @GetMapping("/{id}/logs")
    public ScimConnectionViews.ScimLogPage logs(
            @PathVariable String id,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @CurrentUser UserInfo currentUser) {
        return service.logs(id, page, size, currentUser);
    }
}