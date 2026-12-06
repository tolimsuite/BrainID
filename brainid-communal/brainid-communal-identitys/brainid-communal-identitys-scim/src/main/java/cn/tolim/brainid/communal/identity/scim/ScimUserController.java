package cn.tolim.brainid.communal.identity.scim;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

import cn.tolim.brainid.communal.identity.scim.patch.ScimPatch;
import cn.tolim.brainid.communal.identity.scim.resources.ScimParameters;
import cn.tolim.brainid.communal.identity.scim.resources.ScimSearchResult;
import cn.tolim.brainid.communal.identity.scim.resources.ScimUser;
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
@RequestMapping(value = "/open/idm/SCIM/v2/Users")
public class ScimUserController {

    private final ScimUserService userService;

    public ScimUserController(ScimUserService userService) {
        this.userService = userService;
    }

    @Operation(summary = "查询用户")
    @GetMapping(value = "/{id}")
    public ScimUser get(@PathVariable String id, HttpServletRequest request) {
        return userService.get(OpenApiTenant.require(request), id);
    }

    @Operation(summary = "创建用户")
    @PostMapping
    public ScimUser create(@RequestBody ScimUser user, HttpServletRequest request) {
        return userService.create(OpenApiTenant.require(request), user);
    }

    @Operation(summary = "全量替换用户")
    @PutMapping(value = "/{id}")
    public ScimUser replace(@PathVariable String id, @RequestBody ScimUser user,
                            HttpServletRequest request) {
        return userService.replace(OpenApiTenant.require(request), id, user);
    }

    @Operation(summary = "部分更新用户")
    @PatchMapping(value = "/{id}", consumes = {MediaType.APPLICATION_JSON_VALUE,
            "application/scim+json"})
    public ScimUser patch(@PathVariable String id, @RequestBody ScimPatch patch,
                          HttpServletRequest request) {
        return userService.patch(OpenApiTenant.require(request), id, patch);
    }

    @Operation(summary = "删除用户")
    @DeleteMapping(value = "/{id}")
    public void delete(@PathVariable String id, HttpServletRequest request) {
        userService.delete(OpenApiTenant.require(request), id);
    }

    @Operation(summary = "查询用户")
    @GetMapping
    public ScimSearchResult<ScimUser> searchWithGet(
            @ModelAttribute ScimParameters requestParameters, HttpServletRequest request) {
        return userService.search(OpenApiTenant.require(request), requestParameters);
    }

    @Operation(summary = "搜索用户")
    @PostMapping(value = "/.search")
    public ScimSearchResult<ScimUser> searchWithPost(
            @ModelAttribute ScimParameters requestParameters, HttpServletRequest request) {
        return userService.search(OpenApiTenant.require(request), requestParameters);
    }
}
