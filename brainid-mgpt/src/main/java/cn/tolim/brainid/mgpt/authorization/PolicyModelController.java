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
@RequestMapping("/policy-models")
public class PolicyModelController {

    private final PolicyModelApplicationService service;

    public PolicyModelController(PolicyModelApplicationService service) {
        this.service = service;
    }

    @Operation(summary = "分页查询策略模型")
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public AuthorizationPage<PolicyModelViews.PolicyModelView> models(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @CurrentUser UserInfo currentUser) {
        return service.models(page, size, currentUser);
    }

    @Operation(summary = "查询策略模型详情")
    @GetMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public PolicyModelViews.PolicyModelView model(@PathVariable String id,
                                                  @CurrentUser UserInfo currentUser) {
        return service.model(id, currentUser);
    }

    @Operation(summary = "创建策略模型")
    @PostMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<PolicyModelViews.PolicyModelView> create(
            @Valid @RequestBody PolicyModelViews.PolicyModelRequest request,
            @CurrentUser UserInfo currentUser) {
        PolicyModelViews.PolicyModelView created = service.create(request, currentUser);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @Operation(summary = "更新策略模型")
    @PutMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public PolicyModelViews.PolicyModelView update(
            @PathVariable String id,
            @Valid @RequestBody PolicyModelViews.PolicyModelRequest request,
            @CurrentUser UserInfo currentUser) {
        return service.update(id, request, currentUser);
    }

    @Operation(summary = "删除策略模型")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id,
                                       @CurrentUser UserInfo currentUser) {
        service.delete(id, currentUser);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "校验策略模型")
    @PostMapping(value = "/{id}/validate", produces = MediaType.APPLICATION_JSON_VALUE)
    public PolicyModelViews.PolicyModelValidationView validate(
            @PathVariable String id,
            @CurrentUser UserInfo currentUser) {
        return service.validate(id, currentUser);
    }
}