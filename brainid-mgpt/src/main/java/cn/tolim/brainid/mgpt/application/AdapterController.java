package cn.tolim.brainid.mgpt.application;

import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/config/adapters")
public class AdapterController {

    private final ApplicationManagementService service;

    public AdapterController(ApplicationManagementService service) {
        this.service = service;
    }

    @Operation(summary = "分页查询适配器")
    @GetMapping(value = "/fetch", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<PageResult<AdapterDto>> fetch(@ModelAttribute AdapterQuery query) {
        return ApiEnvelope.success(service.fetchAdapters(query));
    }

    @Operation(summary = "检查适配器是否存在")
    @GetMapping(value = "/query", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<AdapterDto> query(
            @ModelAttribute AdapterQuery query,
            @CurrentUser UserInfo currentUser) {
        return service.hasAdapter(query)
                ? ApiEnvelope.success()
                : ApiEnvelope.failure("No adapter matched the query");
    }

    @Operation(summary = "获取适配器详情")
    @GetMapping(value = "/get/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<AdapterDto> get(@PathVariable String id) {
        return ApiEnvelope.success(service.getAdapter(id));
    }

    @Operation(summary = "新增适配器")
    @PostMapping(value = "/add", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<AdapterDto> create(
            @Valid @RequestBody AdapterDto request,
            @CurrentUser UserInfo currentUser) {
        service.createAdapter(request);
        return ApiEnvelope.success();
    }

    @Operation(summary = "更新适配器")
    @PutMapping(value = "/update", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<AdapterDto> update(
            @Valid @RequestBody AdapterDto request,
            @CurrentUser UserInfo currentUser) {
        service.updateAdapter(request);
        return ApiEnvelope.success();
    }

    @Operation(summary = "删除适配器")
    @DeleteMapping(value = "/delete", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<AdapterDto> delete(
            @RequestParam List<String> ids,
            @CurrentUser UserInfo currentUser) {
        service.deleteAdapters(ids);
        return ApiEnvelope.success();
    }
}