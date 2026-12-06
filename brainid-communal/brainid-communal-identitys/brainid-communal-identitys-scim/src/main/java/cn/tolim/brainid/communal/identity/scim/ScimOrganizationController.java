package cn.tolim.brainid.communal.identity.scim;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

import cn.tolim.brainid.communal.identity.scim.patch.ScimPatch;
import cn.tolim.brainid.communal.identity.scim.resources.ScimOrganization;
import cn.tolim.brainid.communal.identity.scim.resources.ScimParameters;
import cn.tolim.brainid.communal.identity.scim.resources.ScimSearchResult;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@SecurityRequirement(name = "basicAuth")
@RequestMapping(value = "/open/idm/SCIM/v2/Organizations")
public class ScimOrganizationController {

    private final ScimOrganizationService organizationService;

    public ScimOrganizationController(ScimOrganizationService organizationService) {
        this.organizationService = organizationService;
    }

    @Operation(summary = "查询组织")
    @GetMapping(value = "/{id}")
    public ScimOrganization get(@PathVariable String id, HttpServletRequest request) {
        return organizationService.get(OpenApiTenant.require(request), id);
    }

    @Operation(summary = "创建组织")
    @PostMapping
    public ScimOrganization create(@RequestBody ScimOrganization organization,
                                   HttpServletRequest request) {
        return organizationService.create(OpenApiTenant.require(request), organization);
    }

    @Operation(summary = "全量替换组织")
    @PutMapping(value = "/{id}")
    public ScimOrganization replace(@PathVariable String id,
                                    @RequestBody ScimOrganization organization,
                                    HttpServletRequest request) {
        return organizationService.replace(OpenApiTenant.require(request), id, organization);
    }

    @Operation(summary = "部分更新组织")
    @PatchMapping(value = "/{id}", consumes = {MediaType.APPLICATION_JSON_VALUE,
            "application/scim+json"})
    public ScimOrganization patch(@PathVariable String id, @RequestBody ScimPatch patch,
                                  HttpServletRequest request) {
        return organizationService.patch(OpenApiTenant.require(request), id, patch);
    }

    @Operation(summary = "删除组织")
    @DeleteMapping(value = "/{id}")
    public void delete(@PathVariable String id, HttpServletRequest request) {
        organizationService.delete(OpenApiTenant.require(request), id);
    }

    @Operation(summary = "查询组织")
    @GetMapping
    public ScimSearchResult<ScimOrganization> searchWithGet(
            @ModelAttribute ScimParameters requestParameters, HttpServletRequest request) {
        return organizationService.search(OpenApiTenant.require(request), requestParameters);
    }

    @Operation(summary = "搜索组织")
    @PostMapping(value = "/.search")
    public ScimSearchResult<ScimOrganization> searchWithPost(
            @ModelAttribute ScimParameters requestParameters, HttpServletRequest request) {
        return organizationService.search(OpenApiTenant.require(request), requestParameters);
    }
}
