package cn.tolim.brainid.mgpt.synchronization;

import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/config/synchronizers")
public class SynchronizersController {

    private final SynchronizationApplicationService service;

    public SynchronizersController(SynchronizationApplicationService service) {
        this.service = service;
    }

    @Operation(summary = "分页查询同步器")
    @GetMapping(value = "/fetch", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<PageResult<SynchronizationViews.Synchronizer>> fetch(
            @ModelAttribute SynchronizerQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(service.synchronizers(query, currentUser));
    }

    @Operation(summary = "查询同步器详情")
    @GetMapping(value = "/get/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<SynchronizationViews.Synchronizer> get(
            @PathVariable String id,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(service.synchronizer(id, currentUser));
    }

    @Operation(summary = "创建同步器")
    @PostMapping(value = "/add", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> add(
            @Valid @RequestBody SynchronizationViews.Synchronizer request,
            @CurrentUser UserInfo currentUser) {
        service.createSynchronizer(request, currentUser);
        return ApiEnvelope.success();
    }

    @Operation(summary = "更新同步器")
    @PutMapping(value = "/update", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> update(
            @Valid @RequestBody SynchronizationViews.Synchronizer request,
            @CurrentUser UserInfo currentUser) {
        service.updateSynchronizer(request, currentUser);
        return ApiEnvelope.success();
    }

    @Operation(summary = "删除同步器")
    @DeleteMapping(value = "/delete", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> delete(
            @RequestParam List<String> ids,
            @CurrentUser UserInfo currentUser) {
        service.deleteSynchronizers(ids, currentUser);
        return ApiEnvelope.success();
    }

    @Operation(summary = "触发同步器执行同步")
    @PostMapping(value = "/synchr", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<SynchronizationViews.SyncRunResponse> synchronize(
            @RequestParam String id,
            @RequestParam(required = false) String mode,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(service.execute(id, mode, currentUser));
    }

    @Operation(summary = "查询同步器检查点")
    @GetMapping(value = "/{id}/checkpoints", produces = MediaType.APPLICATION_JSON_VALUE)
    public SynchronizationViews.SyncCheckpointList checkpoints(
            @PathVariable String id,
            @CurrentUser UserInfo currentUser) {
        return service.checkpoints(id, currentUser);
    }

    @Operation(summary = "删除同步器检查点")
    @DeleteMapping(value = "/{id}/checkpoints/{resource}")
    public ResponseEntity<Void> deleteCheckpoint(
            @PathVariable String id,
            @PathVariable String resource,
            @CurrentUser UserInfo currentUser) {
        service.deleteCheckpoint(id, resource, currentUser);
        return ResponseEntity.noContent().build();
    }
}
