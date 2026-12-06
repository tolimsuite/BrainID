package cn.tolim.brainid.mgpt.permission;

import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/permissions/permission")
public class PermissionController {

    private final PermissionApplicationService permissionApplicationService;

    public PermissionController(
            PermissionApplicationService permissionApplicationService) {
        this.permissionApplicationService = permissionApplicationService;
    }

    @Operation(summary = "更新权限")
    @PutMapping("/update")
    public ApiEnvelope<Void> update(
            @RequestBody PermissionViews.PermissionRequest request,
            @CurrentUser UserInfo currentUser) {
        permissionApplicationService.updatePermissions(request, currentUser);
        return ApiEnvelope.success();
    }

    @Operation(summary = "查询权限列表")
    @GetMapping("/get")
    public ApiEnvelope<List<PermissionViews.PermissionView>> get(
            @ModelAttribute PermissionViews.PermissionRequest request,
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(permissionApplicationService.permissions(
                request.appId(), request.groupId(), currentUser));
    }
}