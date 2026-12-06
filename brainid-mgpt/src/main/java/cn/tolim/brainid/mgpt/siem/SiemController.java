package cn.tolim.brainid.mgpt.siem;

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
@RequestMapping("/siem")
public class SiemController {

    private final SiemApplicationService service;

    public SiemController(SiemApplicationService service) {
        this.service = service;
    }

    @Operation(summary = "分页查询 SIEM 外发目标")
    @GetMapping("/targets")
    public PageResult<SiemViews.Target> list(
            @RequestParam(name = "page", required = false) Integer page,
            @RequestParam(name = "size", required = false) Integer size,
            @CurrentUser UserInfo currentUser) {
        return service.list(page, size, currentUser);
    }

    @Operation(summary = "创建 SIEM 外发目标")
    @PostMapping("/targets")
    public ResponseEntity<SiemViews.Target> create(
            @Valid @RequestBody SiemViews.TargetRequest request,
            @CurrentUser UserInfo currentUser) {
        SiemViews.Target created = service.create(request, currentUser);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri()).body(created);
    }

    @Operation(summary = "查询 SIEM 外发目标详情")
    @GetMapping("/targets/{id}")
    public SiemViews.Target get(@PathVariable("id") String id,
                                @CurrentUser UserInfo currentUser) {
        return service.get(id, currentUser);
    }

    @Operation(summary = "更新 SIEM 外发目标")
    @PutMapping("/targets/{id}")
    public SiemViews.Target update(@PathVariable("id") String id,
                                   @Valid @RequestBody SiemViews.TargetRequest request,
                                   @CurrentUser UserInfo currentUser) {
        return service.update(id, request, currentUser);
    }

    @Operation(summary = "删除 SIEM 外发目标")
    @DeleteMapping("/targets/{id}")
    public ResponseEntity<Void> delete(@PathVariable("id") String id,
                                       @CurrentUser UserInfo currentUser) {
        service.delete(id, currentUser);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "测试 SIEM 外发连通性")
    @PostMapping("/test")
    public SiemViews.TestResult test(@Valid @RequestBody SiemViews.TestRequest request,
                                     @CurrentUser UserInfo currentUser) {
        return service.test(request, currentUser);
    }
}