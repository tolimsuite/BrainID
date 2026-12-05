package cn.tolim.brainid.sso.oauth;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.protocol.oauth20.device.DeviceCodeService;
import cn.tolim.brainid.communal.protocol.oauth20.device.DeviceViews;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "OAuth 2.0 设备授权确认")
@RestController
public class DeviceApprovalController {

    private final DeviceCodeService deviceCodeService;
    private final AppsService appsService;
    private final ApprovalRateLimiter rateLimiter;

    public DeviceApprovalController(DeviceCodeService deviceCodeService,
                                    AppsService appsService,
                                    ApprovalRateLimiter rateLimiter) {
        this.deviceCodeService = deviceCodeService;
        this.appsService = appsService;
        this.rateLimiter = rateLimiter;
    }

    @Operation(summary = "设备授权确认详情", operationId = "oauthDeviceApprovalGet")
    @GetMapping(ApiVersion.PREFIX + "/sign/device")
    public OauthViews.DeviceApproval approval(
            @RequestParam(name = "user_code") String userCode,
            @CurrentUser UserInfo currentUser) {
        rateLimiter.check(currentUser.getSessionId(), "device");
        DeviceViews.Approval approval =
                deviceCodeService.describe(currentUser.getInstId(), userCode);
        return new OauthViews.DeviceApproval(
                userCode,
                approval.clientId(),
                clientName(approval.clientId()),
                approval.scopes(),
                approval.status());
    }

    @Operation(summary = "设备授权确认提交", operationId = "oauthDeviceApprovalSubmit")
    @PostMapping(ApiVersion.PREFIX + "/sign/device")
    public DeviceViews.Decision submit(
            @Valid @RequestBody OauthViews.DeviceApprovalSubmit body,
            @CurrentUser UserInfo currentUser) {
        rateLimiter.check(currentUser.getSessionId(), "device");
        return deviceCodeService.decide(currentUser.getInstId(), currentUser.getId(),
                body.userCode(), body.approve());
    }

    private String clientName(String clientId) {
        Apps app = appsService.get(clientId, true);
        // Legacy clients can exist without an application row.
        return app == null ? clientId : app.getAppName();
    }
}