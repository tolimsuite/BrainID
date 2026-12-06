package cn.tolim.brainid.mgpt.application;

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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping({"/apps/extendedapi", "/apps/extendapi"})
public class ExtendedApiDetailsController {

    private final ApplicationDetailsService service;

    public ExtendedApiDetailsController(ApplicationDetailsService service) {
        this.service = service;
    }

    @Operation(summary = "初始化扩展 API 应用配置模板")
    @GetMapping(value = "/init", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<ApplicationDetailsDto> initialize() {
        return ApiEnvelope.success(service.initialize(ApplicationProtocol.EXTENDED_API));
    }

    @Operation(summary = "获取扩展 API 应用配置")
    @GetMapping(value = "/get/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<ApplicationDetailsDto> get(@PathVariable String id,
                                                  @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(service.get(
                ApplicationProtocol.EXTENDED_API, id, currentUser));
    }

    @Operation(summary = "新增扩展 API 应用")
    @PostMapping(value = "/add", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<ApplicationDetailsDto> create(
            @Valid @RequestBody ApplicationDetailsDto request,
            @CurrentUser UserInfo currentUser) {
        service.create(ApplicationProtocol.EXTENDED_API, request, currentUser);
        return ApiEnvelope.success();
    }

    @Operation(summary = "更新扩展 API 应用配置")
    @PutMapping(value = "/update", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<ApplicationDetailsDto> update(
            @Valid @RequestBody ApplicationDetailsDto request,
            @CurrentUser UserInfo currentUser) {
        service.update(ApplicationProtocol.EXTENDED_API, request, currentUser);
        return ApiEnvelope.success();
    }

    @Operation(summary = "删除扩展 API 应用")
    @DeleteMapping(value = "/delete", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<ApplicationDetailsDto> delete(
            @RequestParam List<String> ids,
            @CurrentUser UserInfo currentUser) {
        service.delete(ApplicationProtocol.EXTENDED_API, ids, currentUser);
        return ApiEnvelope.success();
    }
}