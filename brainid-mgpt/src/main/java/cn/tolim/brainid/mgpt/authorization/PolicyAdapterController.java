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
@RequestMapping("/policy-adapters")
public class PolicyAdapterController {

    private final PolicyAdapterApplicationService service;

    public PolicyAdapterController(PolicyAdapterApplicationService service) {
        this.service = service;
    }

    @Operation(summary = "分页查询策略适配器")
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public AuthorizationPage<PolicyAdapterViews.PolicyAdapterView> adapters(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @CurrentUser UserInfo currentUser) {
        return service.adapters(page, size, currentUser);
    }

    @Operation(summary = "查询策略适配器详情")
    @GetMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public PolicyAdapterViews.PolicyAdapterView adapter(@PathVariable String id,
                                                        @CurrentUser UserInfo currentUser) {
        return service.adapter(id, currentUser);
    }

    @Operation(summary = "创建策略适配器")
    @PostMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<PolicyAdapterViews.PolicyAdapterView> create(
            @Valid @RequestBody PolicyAdapterViews.PolicyAdapterRequest request,
            @CurrentUser UserInfo currentUser) {
        PolicyAdapterViews.PolicyAdapterView created = service.create(request, currentUser);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @Operation(summary = "更新策略适配器")
    @PutMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public PolicyAdapterViews.PolicyAdapterView update(
            @PathVariable String id,
            @Valid @RequestBody PolicyAdapterViews.PolicyAdapterRequest request,
            @CurrentUser UserInfo currentUser) {
        return service.update(id, request, currentUser);
    }

    @Operation(summary = "删除策略适配器")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id,
                                       @CurrentUser UserInfo currentUser) {
        service.delete(id, currentUser);
        return ResponseEntity.noContent().build();
    }
}