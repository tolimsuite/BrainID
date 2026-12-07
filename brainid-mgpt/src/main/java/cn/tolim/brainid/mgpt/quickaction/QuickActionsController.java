package cn.tolim.brainid.mgpt.quickaction;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.mgpt.support.PageResult;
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

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/quick-actions")
public class QuickActionsController {

    private final QuickActionApplicationService service;

    public QuickActionsController(QuickActionApplicationService service) {
        this.service = service;
    }

    @Operation(summary = "分页查询当前用户的快捷操作")
    @GetMapping
    public PageResult<QuickActionViews.QuickActionView> fetch(
            @RequestParam(name = "page", required = false) Integer page,
            @RequestParam(name = "size", required = false) Integer size,
            @CurrentUser UserInfo currentUser) {
        return service.fetch(page, size, currentUser);
    }

    @Operation(summary = "创建快捷操作")
    @PostMapping
    public ResponseEntity<QuickActionViews.QuickActionView> create(
            @Valid @RequestBody QuickActionViews.QuickActionRequest request,
            @CurrentUser UserInfo currentUser) {
        QuickActionViews.QuickActionView created = service.create(request, currentUser);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri()).body(created);
    }

    @Operation(summary = "更新快捷操作")
    @PutMapping("/{id}")
    public QuickActionViews.QuickActionView update(
            @PathVariable("id") String id,
            @Valid @RequestBody QuickActionViews.QuickActionRequest request,
            @CurrentUser UserInfo currentUser) {
        return service.update(id, request, currentUser);
    }

    @Operation(summary = "删除快捷操作")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable("id") String id,
                                       @CurrentUser UserInfo currentUser) {
        service.delete(id, currentUser);
        return ResponseEntity.noContent().build();
    }
}