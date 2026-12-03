package cn.tolim.brainid.mgpt.permission;

import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/permissions/rolemembers")
public class RoleMemberController {

    private final PermissionApplicationService permissionApplicationService;

    public RoleMemberController(
            PermissionApplicationService permissionApplicationService) {
        this.permissionApplicationService = permissionApplicationService;
    }

    @GetMapping("/fetch")
    public ApiEnvelope<PageResult<PermissionViews.RoleMemberView>> fetch(
            @ModelAttribute PermissionViews.RoleMemberQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(
                permissionApplicationService.roleMembers(query, currentUser));
    }

    @GetMapping("/memberInRole")
    public ApiEnvelope<PageResult<PermissionViews.RoleMemberView>> memberInRole(
            @ModelAttribute PermissionViews.RoleMemberQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(
                permissionApplicationService.membersInRole(query, currentUser));
    }

    @GetMapping("/memberNotInRole")
    public ApiEnvelope<PageResult<PermissionViews.RoleMemberView>> memberNotInRole(
            @ModelAttribute PermissionViews.RoleMemberQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(
                permissionApplicationService.membersNotInRole(query, currentUser));
    }

    @GetMapping("/memberPostNotInRole")
    public ApiEnvelope<PageResult<PermissionViews.RoleMemberView>> memberPostNotInRole(
            @ModelAttribute PermissionViews.RoleMemberQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(
                permissionApplicationService.membersPostNotInRole(query, currentUser));
    }

    @GetMapping("/rolesNoMember")
    public ApiEnvelope<PageResult<PermissionViews.RoleView>> rolesNoMember(
            @ModelAttribute PermissionViews.RoleMemberQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(
                permissionApplicationService.rolesWithoutMember(query, currentUser));
    }

    @PostMapping("/add")
    public ApiEnvelope<Void> add(
            @RequestBody PermissionViews.RoleMemberRequest request,
            @CurrentUser UserInfo currentUser) {
        permissionApplicationService.addRoleMembers(request, currentUser);
        return ApiEnvelope.success();
    }

    @PostMapping("/addMember2Roles")
    public ApiEnvelope<Void> addMemberToRoles(
            @RequestBody PermissionViews.RoleMemberRequest request,
            @CurrentUser UserInfo currentUser) {
        permissionApplicationService.addMemberToRoles(request, currentUser);
        return ApiEnvelope.success();
    }

    @DeleteMapping("/delete")
    public ApiEnvelope<Void> delete(@RequestParam List<String> ids,
                                    @CurrentUser UserInfo currentUser) {
        permissionApplicationService.deleteRoleMembers(ids, currentUser);
        return ApiEnvelope.success();
    }
}
