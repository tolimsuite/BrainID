package cn.tolim.brainid.mgpt.action;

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
@RequestMapping("/config/actions")
public class ActionController {

    private final ActionApplicationService service;

    public ActionController(ActionApplicationService service) {
        this.service = service;
    }

    @Operation(summary = "分页查询操作钩子")
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ActionViews.ActionPage actions(
            @RequestParam(required = false) String appId,
            @RequestParam(required = false) String hookType,
            @RequestParam(required = false) Boolean enabled,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @CurrentUser UserInfo currentUser) {
        return service.actions(appId, hookType, enabled, page, size, currentUser);
    }

    @Operation(summary = "创建操作钩子")
    @PostMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ActionViews.ActionView> create(
            @Valid @RequestBody ActionViews.ActionRequest request,
            @CurrentUser UserInfo currentUser) {
        ActionViews.ActionView created = service.create(request, currentUser);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @Operation(summary = "更新操作钩子")
    @PutMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ActionViews.ActionView update(
            @PathVariable String id,
            @Valid @RequestBody ActionViews.ActionRequest request,
            @CurrentUser UserInfo currentUser) {
        return service.update(id, request, currentUser);
    }

    @Operation(summary = "删除操作钩子")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id,
                                       @CurrentUser UserInfo currentUser) {
        service.delete(id, currentUser);
        return ResponseEntity.noContent().build();
    }
}