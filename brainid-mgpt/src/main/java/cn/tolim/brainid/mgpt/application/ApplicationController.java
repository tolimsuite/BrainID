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
@RequestMapping("/apps")
public class ApplicationController {

    private final ApplicationManagementService service;

    public ApplicationController(ApplicationManagementService service) {
        this.service = service;
    }

    @Operation(summary = "初始化应用配置模板")
    @GetMapping(value = "/init", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<ApplicationDto> initialize() {
        return ApiEnvelope.success(service.initialize());
    }

    @Operation(summary = "分页查询应用")
    @GetMapping(value = "/fetch", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<PageResult<ApplicationDto>> fetch(
            @ModelAttribute ApplicationQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(service.fetch(query, currentUser));
    }

    @Operation(summary = "检查应用是否存在")
    @GetMapping(value = "/query", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<ApplicationDto> query(
            @ModelAttribute ApplicationQuery query,
            @CurrentUser UserInfo currentUser) {
        return service.hasApplication(query, currentUser)
                ? ApiEnvelope.success()
                : ApiEnvelope.failure("No application matched the query");
    }

    @Operation(summary = "获取应用详情")
    @GetMapping(value = "/get/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<ApplicationDto> get(@PathVariable String id,
                                           @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(service.get(id, currentUser));
    }

    @Operation(summary = "新增应用")
    @PostMapping(value = "/add", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<ApplicationDto> create(
            @Valid @RequestBody ApplicationDto request,
            @CurrentUser UserInfo currentUser) {
        service.create(request, currentUser);
        return ApiEnvelope.success();
    }

    @Operation(summary = "更新应用")
    @PutMapping(value = "/update", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<ApplicationDto> update(
            @Valid @RequestBody ApplicationDto request,
            @CurrentUser UserInfo currentUser) {
        service.update(request, currentUser);
        return ApiEnvelope.success();
    }

    @Operation(summary = "删除应用")
    @DeleteMapping(value = "/delete", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<ApplicationDto> delete(
            @RequestParam List<String> ids,
            @CurrentUser UserInfo currentUser) {
        service.delete(ids, currentUser);
        return ApiEnvelope.success();
    }

    @Operation(summary = "更新应用扩展属性")
    @PostMapping("/updateExtendAttr")
    public ApiEnvelope<ApplicationDto> updateExtendAttribute(
            @Valid @RequestBody ApplicationDto request,
            @CurrentUser UserInfo currentUser) {
        service.updateExtendAttribute(request, currentUser);
        return ApiEnvelope.success();
    }

    @Operation(summary = "生成应用密钥")
    @PostMapping("/generate/secret/{type}")
    public ApiEnvelope<String> generateSecret(
            @PathVariable String type,
            @RequestParam(required = false) String id) {
        return ApiEnvelope.success(service.generateSecret(type, id));
    }
}