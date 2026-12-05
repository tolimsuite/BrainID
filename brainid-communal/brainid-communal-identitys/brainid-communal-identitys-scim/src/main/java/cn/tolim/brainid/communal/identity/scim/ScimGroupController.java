package cn.tolim.brainid.communal.identity.scim;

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
@RequestMapping(value = "/api/idm/SCIM/v2/Groups")
public class ScimGroupController {

    private final ScimGroupService groupService;

    public ScimGroupController(ScimGroupService groupService) {
        this.groupService = groupService;
    }

    @GetMapping(value = "/{id}")
    public ScimGroup get(@PathVariable String id, HttpServletRequest request) {
        return groupService.get(OpenApiTenant.require(request), id);
    }

    @PostMapping
    public ScimGroup create(@RequestBody ScimGroup group, HttpServletRequest request) {
        return groupService.create(OpenApiTenant.require(request), group);
    }

    @PutMapping(value = "/{id}")
    public ScimGroup replace(@PathVariable String id, @RequestBody ScimGroup group,
                             HttpServletRequest request) {
        return groupService.replace(OpenApiTenant.require(request), id, group);
    }

    @PatchMapping(value = "/{id}", consumes = {MediaType.APPLICATION_JSON_VALUE,
            "application/scim+json"})
    public ScimGroup patch(@PathVariable String id, @RequestBody ScimPatch patch,
                           HttpServletRequest request) {
        return groupService.patch(OpenApiTenant.require(request), id, patch);
    }

    @DeleteMapping(value = "/{id}")
    public void delete(@PathVariable String id, HttpServletRequest request) {
        groupService.delete(OpenApiTenant.require(request), id);
    }

    @GetMapping
    public ScimSearchResult<ScimGroup> searchWithGet(
            @ModelAttribute ScimParameters requestParameters, HttpServletRequest request) {
        return groupService.search(OpenApiTenant.require(request), requestParameters);
    }

    @PostMapping(value = "/.search")
    public ScimSearchResult<ScimGroup> searchWithPost(
            @ModelAttribute ScimParameters requestParameters, HttpServletRequest request) {
        return groupService.search(OpenApiTenant.require(request), requestParameters);
    }
}