package cn.tolim.brainid.mgpt.synchronization;

import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/config/synchronizers")
public class SynchronizerMappingsController {

    private final SynchronizationApplicationService service;

    public SynchronizerMappingsController(SynchronizationApplicationService service) {
        this.service = service;
    }

    @Operation(summary = "查询同步器属性映射列表")
    @GetMapping(value = "/mapping-list/{syncId}",
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<List<SynchronizationViews.SyncMapping>> mappings(
            @PathVariable Long syncId,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(service.mappings(syncId, currentUser));
    }

    @Operation(summary = "查询同步器属性映射详情")
    @GetMapping(value = "/mapping-get/{id}",
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<SynchronizationViews.SyncMapping> mapping(
            @PathVariable Long id,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(service.mapping(id, currentUser));
    }

    @Operation(summary = "删除同步器属性映射")
    @DeleteMapping(value = "/mapping-delete/{id}",
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> deleteMapping(
            @PathVariable Long id,
            @CurrentUser UserInfo currentUser) {
        service.deleteMapping(id, currentUser);
        return ApiEnvelope.success();
    }

    @Operation(summary = "创建同步器属性映射")
    @PostMapping(value = "/mapping-add",
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> addMapping(
            @Valid @RequestBody SynchronizationViews.SyncMapping request,
            @CurrentUser UserInfo currentUser) {
        service.createMapping(request, currentUser);
        return ApiEnvelope.success();
    }

    @Operation(summary = "更新同步器属性映射")
    @PutMapping(value = "/mapping-update",
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> updateMapping(
            @Valid @RequestBody SynchronizationViews.SyncMapping request,
            @CurrentUser UserInfo currentUser) {
        service.updateMapping(request, currentUser);
        return ApiEnvelope.success();
    }
}
