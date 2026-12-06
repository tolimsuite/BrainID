package cn.tolim.brainid.mgpt.permission;

import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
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
@RequestMapping("/permissions/roles")
public class RolesController {

    private final PermissionApplicationService permissionApplicationService;

    public RolesController(
            PermissionApplicationService permissionApplicationService) {
        this.permissionApplicationService = permissionApplicationService;
    }

    @Operation(summary = "分页查询角色")
    @GetMapping("/fetch")
    public ApiEnvelope<PageResult<PermissionViews.RoleView>> fetch(
            @ModelAttribute PermissionViews.RoleQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(
                permissionApplicationService.roles(query, currentUser));
    }

    @Operation(summary = "检查角色是否存在")
    @GetMapping("/query")
    public ApiEnvelope<Void> query(
            @ModelAttribute PermissionViews.RoleQuery query,
            @CurrentUser UserInfo currentUser) {
        return permissionApplicationService.queryRoles(query, currentUser);
    }

    @Operation(summary = "获取角色详情")
    @GetMapping("/get/{id}")
    public ApiEnvelope<PermissionViews.RoleView> get(
            @PathVariable String id,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(permissionApplicationService.role(id, currentUser));
    }

    @Operation(summary = "获取角色继承链")
    @GetMapping("/chain/{id}")
    public ApiEnvelope<PermissionViews.RoleChainView> chain(
            @PathVariable String id,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(permissionApplicationService.roleChain(id, currentUser));
    }

    @Operation(summary = "查询用户的有效角色")
    @GetMapping("/effective")
    public ApiEnvelope<List<PermissionViews.RoleView>> effective(
            @RequestParam String userId,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(
                permissionApplicationService.effectiveRoles(userId, currentUser));
    }

    @Operation(summary = "新增角色")
    @PostMapping("/add")
    public ApiEnvelope<Void> add(@RequestBody PermissionViews.RoleView request,
                                 @CurrentUser UserInfo currentUser) {
        permissionApplicationService.createRole(request, currentUser);
        return ApiEnvelope.success();
    }

    @Operation(summary = "更新角色")
    @PutMapping("/update")
    public ApiEnvelope<Void> update(@RequestBody PermissionViews.RoleView request,
                                    @CurrentUser UserInfo currentUser) {
        permissionApplicationService.updateRole(request, currentUser);
        return ApiEnvelope.success();
    }

    @Operation(summary = "删除角色")
    @DeleteMapping("/delete")
    public ApiEnvelope<Void> delete(@RequestParam List<String> ids,
                                    @CurrentUser UserInfo currentUser) {
        permissionApplicationService.deleteRoles(ids, currentUser);
        return ApiEnvelope.success();
    }
}