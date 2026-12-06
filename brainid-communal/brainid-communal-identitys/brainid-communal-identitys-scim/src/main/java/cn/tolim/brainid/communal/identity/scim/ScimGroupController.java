package cn.tolim.brainid.communal.identity.scim;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

import cn.tolim.brainid.communal.identity.scim.patch.ScimPatch;
import cn.tolim.brainid.communal.identity.scim.resources.ScimGroup;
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
@RequestMapping(value = "/open/idm/SCIM/v2/Groups")
public class ScimGroupController {

    private final ScimGroupService groupService;

    public ScimGroupController(ScimGroupService groupService) {
        this.groupService = groupService;
    }

    @Operation(summary = "查询用户组")
    @GetMapping(value = "/{id}")
    public ScimGroup get(@PathVariable String id, HttpServletRequest request) {
        return groupService.get(OpenApiTenant.require(request), id);
    }

    @Operation(summary = "创建用户组")
    @PostMapping
    public ScimGroup create(@RequestBody ScimGroup group, HttpServletRequest request) {
        return groupService.create(OpenApiTenant.require(request), group);
    }

    @Operation(summary = "全量替换用户组")
    @PutMapping(value = "/{id}")
    public ScimGroup replace(@PathVariable String id, @RequestBody ScimGroup group,
                             HttpServletRequest request) {
        return groupService.replace(OpenApiTenant.require(request), id, group);
    }

    @Operation(summary = "部分更新用户组")
    @PatchMapping(value = "/{id}", consumes = {MediaType.APPLICATION_JSON_VALUE,
            "application/scim+json"})
    public ScimGroup patch(@PathVariable String id, @RequestBody ScimPatch patch,
                           HttpServletRequest request) {
        return groupService.patch(OpenApiTenant.require(request), id, patch);
    }

    @Operation(summary = "删除用户组")
    @DeleteMapping(value = "/{id}")
    public void delete(@PathVariable String id, HttpServletRequest request) {
        groupService.delete(OpenApiTenant.require(request), id);
    }

    @Operation(summary = "查询用户组")
    @GetMapping
    public ScimSearchResult<ScimGroup> searchWithGet(
            @ModelAttribute ScimParameters requestParameters, HttpServletRequest request) {
        return groupService.search(OpenApiTenant.require(request), requestParameters);
    }

    @Operation(summary = "搜索用户组")
    @PostMapping(value = "/.search")
    public ScimSearchResult<ScimGroup> searchWithPost(
            @ModelAttribute ScimParameters requestParameters, HttpServletRequest request) {
        return groupService.search(OpenApiTenant.require(request), requestParameters);
    }
}
