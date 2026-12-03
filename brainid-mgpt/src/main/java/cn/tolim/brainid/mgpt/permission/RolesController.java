package cn.tolim.brainid.mgpt.permission;

import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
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

@RestController
@RequestMapping("/permissions/roles")
public class RolesController {

    private final PermissionApplicationService permissionApplicationService;

    public RolesController(
            PermissionApplicationService permissionApplicationService) {
        this.permissionApplicationService = permissionApplicationService;
    }

    @GetMapping("/fetch")
    public ApiEnvelope<PageResult<PermissionViews.RoleView>> fetch(
            @ModelAttribute PermissionViews.RoleQuery query,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(
                permissionApplicationService.roles(query, currentUser));
    }

    @GetMapping("/query")
    public ApiEnvelope<Void> query(
            @ModelAttribute PermissionViews.RoleQuery query,
            @CurrentUser UserInfo currentUser) {
        return permissionApplicationService.queryRoles(query, currentUser);
    }

    @GetMapping("/get/{id}")
    public ApiEnvelope<PermissionViews.RoleView> get(
            @PathVariable String id,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(permissionApplicationService.role(id, currentUser));
    }

    @PostMapping("/add")
    public ApiEnvelope<Void> add(@RequestBody PermissionViews.RoleView request,
                                 @CurrentUser UserInfo currentUser) {
        permissionApplicationService.createRole(request, currentUser);
        return ApiEnvelope.success();
    }

    @PutMapping("/update")
    public ApiEnvelope<Void> update(@RequestBody PermissionViews.RoleView request,
                                    @CurrentUser UserInfo currentUser) {
        permissionApplicationService.updateRole(request, currentUser);
        return ApiEnvelope.success();
    }

    @DeleteMapping("/delete")
    public ApiEnvelope<Void> delete(@RequestParam List<String> ids,
                                    @CurrentUser UserInfo currentUser) {
        permissionApplicationService.deleteRoles(ids, currentUser);
        return ApiEnvelope.success();
    }
}
