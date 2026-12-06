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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/permissions/rolemembers")
public class RoleMemberController {

    private final PermissionApplicationService permissionApplicationService;

    public RoleMemberController(
            PermissionApplicationService permissionApplicationService) {
        this.permissionApplicationService = permissionApplicationService;
    }

    @Operation(summary = "分页查询角色成员")
    @GetMapping("/fetch")
    public ApiEnvelope<PageResult<PermissionViews.RoleMemberView>> fetch(
            @ModelAttribute PermissionViews.RoleMemberQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(
                permissionApplicationService.roleMembers(query, currentUser));
    }

    @Operation(summary = "分页查询角色内成员")
    @GetMapping("/memberInRole")
    public ApiEnvelope<PageResult<PermissionViews.RoleMemberView>> memberInRole(
            @ModelAttribute PermissionViews.RoleMemberQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(
                permissionApplicationService.membersInRole(query, currentUser));
    }

    @Operation(summary = "分页查询未加入角色的成员")
    @GetMapping("/memberNotInRole")
    public ApiEnvelope<PageResult<PermissionViews.RoleMemberView>> memberNotInRole(
            @ModelAttribute PermissionViews.RoleMemberQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(
                permissionApplicationService.membersNotInRole(query, currentUser));
    }

    @Operation(summary = "分页查询未加入角色的岗位")
    @GetMapping("/memberPostNotInRole")
    public ApiEnvelope<PageResult<PermissionViews.RoleMemberView>> memberPostNotInRole(
            @ModelAttribute PermissionViews.RoleMemberQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(
                permissionApplicationService.membersPostNotInRole(query, currentUser));
    }

    @Operation(summary = "分页查询角色内的用户组")
    @GetMapping("/groupsInRole")
    public ApiEnvelope<PageResult<PermissionViews.RoleMemberView>> groupsInRole(
            @ModelAttribute PermissionViews.RoleMemberQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(
                permissionApplicationService.groupsInRole(query, currentUser));
    }

    @Operation(summary = "分页查询未加入角色的用户组")
    @GetMapping("/groupsNotInRole")
    public ApiEnvelope<PageResult<PermissionViews.RoleMemberView>> groupsNotInRole(
            @ModelAttribute PermissionViews.RoleMemberQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(
                permissionApplicationService.groupsNotInRole(query, currentUser));
    }

    @Operation(summary = "统计角色成员数量")
    @GetMapping("/count")
    public ApiEnvelope<Long> count(@RequestParam String roleId,
                                   @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(
                permissionApplicationService.roleMemberCount(roleId, currentUser));
    }

    @Operation(summary = "分页查询无成员的角色")
    @GetMapping("/rolesNoMember")
    public ApiEnvelope<PageResult<PermissionViews.RoleView>> rolesNoMember(
            @ModelAttribute PermissionViews.RoleMemberQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(
                permissionApplicationService.rolesWithoutMember(query, currentUser));
    }

    @Operation(summary = "添加角色成员")
    @PostMapping("/add")
    public ApiEnvelope<Void> add(
            @RequestBody PermissionViews.RoleMemberRequest request,
            @CurrentUser UserInfo currentUser) {
        permissionApplicationService.addRoleMembers(request, currentUser);
        return ApiEnvelope.success();
    }

    @Operation(summary = "将成员加入多个角色")
    @PostMapping("/addMember2Roles")
    public ApiEnvelope<Void> addMemberToRoles(
            @RequestBody PermissionViews.RoleMemberRequest request,
            @CurrentUser UserInfo currentUser) {
        permissionApplicationService.addMemberToRoles(request, currentUser);
        return ApiEnvelope.success();
    }

    @Operation(summary = "删除角色成员")
    @DeleteMapping("/delete")
    public ApiEnvelope<Void> delete(@RequestParam List<String> ids,
                                    @CurrentUser UserInfo currentUser) {
        permissionApplicationService.deleteRoleMembers(ids, currentUser);
        return ApiEnvelope.success();
    }
}