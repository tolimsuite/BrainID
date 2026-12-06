package cn.tolim.brainid.mgpt.migration;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.mgpt.support.PageResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/migrations")
public class MigrationsController {

    private final MigrationJobApplicationService service;

    public MigrationsController(MigrationJobApplicationService service) {
        this.service = service;
    }

    @Operation(summary = "创建 CSV 迁移任务")
    @PostMapping(path = "/csv", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<MigrationViews.JobDetailView> createCsv(
            @Valid @ModelAttribute MigrationViews.CsvMigrationForm form,
            @CurrentUser UserInfo currentUser) {
        MigrationViews.JobDetailView created = service.createCsv(form, currentUser);
        return ResponseEntity.created(location(created.id())).body(created);
    }

    @Operation(summary = "创建 JDBC 迁移任务")
    @PostMapping(path = "/jdbc", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<MigrationViews.JobDetailView> createJdbc(
            @Valid @RequestBody MigrationViews.JdbcMigrationRequest request,
            @CurrentUser UserInfo currentUser) {
        MigrationViews.JobDetailView created = service.createJdbc(request, currentUser);
        return ResponseEntity.created(location(created.id())).body(created);
    }

    @Operation(summary = "分页查询迁移任务")
    @GetMapping
    public PageResult<MigrationViews.JobView> jobs(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @CurrentUser UserInfo currentUser) {
        return service.jobs(page, size, currentUser);
    }

    @Operation(summary = "查询迁移任务详情")
    @GetMapping("/{id}")
    public MigrationViews.JobDetailView job(@PathVariable String id,
                                            @CurrentUser UserInfo currentUser) {
        return service.job(id, currentUser);
    }

    @Operation(summary = "启动迁移任务")
    @PostMapping("/{id}/start")
    public MigrationViews.JobDetailView start(
            @PathVariable String id,
            @Valid @RequestBody(required = false) MigrationViews.RunRequest request,
            @CurrentUser UserInfo currentUser) {
        return service.start(id, request, currentUser);
    }

    @Operation(summary = "重试迁移任务")
    @PostMapping("/{id}/retry")
    public MigrationViews.JobDetailView retry(
            @PathVariable String id,
            @Valid @RequestBody(required = false) MigrationViews.RunRequest request,
            @CurrentUser UserInfo currentUser) {
        return service.retry(id, request, currentUser);
    }

    @Operation(summary = "取消迁移任务")
    @PostMapping("/{id}/cancel")
    public MigrationViews.JobDetailView cancel(@PathVariable String id,
                                               @CurrentUser UserInfo currentUser) {
        return service.cancel(id, currentUser);
    }

    @Operation(summary = "删除迁移任务")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id,
                                       @CurrentUser UserInfo currentUser) {
        service.delete(id, currentUser);
        return ResponseEntity.noContent().build();
    }

    private static URI location(String id) {
        return ServletUriComponentsBuilder.fromCurrentContextPath()
                .path(ApiVersion.PREFIX)
                .path("/migrations/{id}")
                .buildAndExpand(id)
                .toUri();
    }
}