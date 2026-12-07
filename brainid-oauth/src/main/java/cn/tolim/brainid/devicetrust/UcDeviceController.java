package cn.tolim.brainid.devicetrust;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "UC个人中心")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping(ApiVersion.PREFIX + "/uc/devices")
public class UcDeviceController {

    private final DeviceTrustService service;

    public UcDeviceController(DeviceTrustService service) {
        this.service = service;
    }

    @Operation(summary = "当前用户设备列表", operationId = "ucDeviceList")
    @GetMapping
    public DeviceTrustViews.DevicePage list(
            @RequestParam(name = "page", required = false) Integer page,
            @RequestParam(name = "size", required = false) Integer size,
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "state", required = false) String state,
            @CurrentUser UserInfo currentUser) {
        return service.list(currentUser, page, size, q, state);
    }

    @Operation(summary = "撤销全部受信设备", operationId = "ucDeviceRevokeAll")
    @PostMapping("/revoke-all")
    public DeviceTrustViews.RevokedDevices revokeAll(@CurrentUser UserInfo currentUser) {
        return service.revokeAll(currentUser);
    }

    @Operation(summary = "撤销受信设备", operationId = "ucDeviceRevoke")
    @PostMapping("/{id}/revoke")
    public DeviceTrustViews.Device revoke(@PathVariable String id,
                                          @CurrentUser UserInfo currentUser) {
        return service.revoke(currentUser, id);
    }
}