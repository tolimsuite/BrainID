package cn.tolim.brainid.mgpt.radius;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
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

@Tag(name = "RADIUS 客户端")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/radius/clients")
public class RadiusClientController {

    private final RadiusClientApplicationService service;

    public RadiusClientController(RadiusClientApplicationService service) {
        this.service = service;
    }

    @Operation(summary = "分页查询 RADIUS 客户端")
    @GetMapping
    public RadiusClientViews.ClientPage page(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @CurrentUser UserInfo currentUser) {
        return service.page(page, size, currentUser);
    }

    @Operation(summary = "创建 RADIUS 客户端")
    @PostMapping
    public ResponseEntity<RadiusClientViews.ClientView> create(
            @Valid @RequestBody RadiusClientViews.ClientRequest request,
            @CurrentUser UserInfo currentUser) {
        RadiusClientViews.ClientView created = service.create(request, currentUser);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri()).body(created);
    }

    @Operation(summary = "更新 RADIUS 客户端")
    @PutMapping("/{id}")
    public RadiusClientViews.ClientView update(
            @PathVariable String id,
            @Valid @RequestBody RadiusClientViews.ClientRequest request,
            @CurrentUser UserInfo currentUser) {
        return service.update(id, request, currentUser);
    }

    @Operation(summary = "删除 RADIUS 客户端")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id,
                                       @CurrentUser UserInfo currentUser) {
        service.delete(id, currentUser);
        return ResponseEntity.noContent().build();
    }
}