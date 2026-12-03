package cn.tolim.brainid.mgpt.permission;

import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/permissions/permissionRole")
public class PermissionRoleController {

    private final PermissionApplicationService permissionApplicationService;

    public PermissionRoleController(
            PermissionApplicationService permissionApplicationService) {
        this.permissionApplicationService = permissionApplicationService;
    }

    @PutMapping("/update")
    public ApiEnvelope<Void> update(
            @RequestBody PermissionViews.PermissionRoleRequest request,
            @CurrentUser UserInfo currentUser) {
        permissionApplicationService.updatePermissionRoles(request, currentUser);
        return ApiEnvelope.success();
    }

    @GetMapping("/get")
    public ApiEnvelope<List<PermissionViews.PermissionRoleView>> get(
            @ModelAttribute PermissionViews.PermissionRoleRequest request,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(permissionApplicationService.permissionRoles(
                request.appId(), request.roleId(), currentUser));
    }
}
