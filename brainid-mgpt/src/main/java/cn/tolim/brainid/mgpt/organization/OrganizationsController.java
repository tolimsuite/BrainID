package cn.tolim.brainid.mgpt.organization;

import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.http.MediaType;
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
@RequestMapping("/orgs")
public class OrganizationsController {

    private final OrganizationApplicationService service;

    public OrganizationsController(OrganizationApplicationService service) {
        this.service = service;
    }

    @Operation(summary = "分页查询组织")
    @GetMapping(value = "/fetch", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<PageResult<OrganizationView>> fetch(
            @ModelAttribute OrganizationQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(service.fetch(query, currentUser));
    }

    @Operation(summary = "查询组织列表")
    @GetMapping(value = "/query", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<List<OrganizationView>> query(
            @ModelAttribute OrganizationQuery query,
            @CurrentUser UserInfo currentUser) {
        List<OrganizationView> result = service.query(query, currentUser);
        return result == null ? ApiEnvelope.failure("No organizations found")
                : ApiEnvelope.success(result);
    }

    @Operation(summary = "获取组织详情")
    @GetMapping(value = "/get/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<OrganizationView> get(@PathVariable String id,
                                             @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(service.get(id, currentUser));
    }

    @Operation(summary = "新增组织")
    @PostMapping(value = "/add", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> add(@RequestBody OrganizationView request,
                                 @CurrentUser UserInfo currentUser) {
        service.create(request, currentUser);
        return ApiEnvelope.success();
    }

    @Operation(summary = "更新组织")
    @PutMapping(value = "/update", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> update(@RequestBody OrganizationView request,
                                    @CurrentUser UserInfo currentUser) {
        service.update(request, currentUser);
        return ApiEnvelope.success();
    }

    @Operation(summary = "删除组织")
    @DeleteMapping(value = "/delete", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<Void> delete(@RequestParam List<String> ids,
                                    @CurrentUser UserInfo currentUser) {
        service.delete(ids, currentUser);
        return ApiEnvelope.success();
    }

    @Operation(summary = "获取组织树")
    @GetMapping(value = "/tree", produces = MediaType.APPLICATION_JSON_VALUE)
    public ApiEnvelope<TreeAttributesView> tree(@CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(service.tree(currentUser));
    }

    @Operation(summary = "导入组织")
    @PostMapping(value = "/import")
    public ApiEnvelope<Void> importOrganizations(
            @ModelAttribute OrganizationImportForm form,
            @CurrentUser UserInfo currentUser) {
        service.importOrganizations(form, currentUser);
        return ApiEnvelope.success();
    }
}