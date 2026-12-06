package cn.tolim.brainid.sso.oauth;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.protocol.oauth20.ciba.CibaService;
import cn.tolim.brainid.communal.protocol.oauth20.ciba.CibaViews;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "OpenID CIBA 认证确认")
@RestController
public class CibaApprovalController {

    private static final int MAX_PAGE_SIZE = 100;

    private final CibaService cibaService;
    private final AppsService appsService;

    public CibaApprovalController(CibaService cibaService, AppsService appsService) {
        this.cibaService = cibaService;
        this.appsService = appsService;
    }

    @Operation(summary = "待确认的 CIBA 认证请求", operationId = "oauthCibaPending")
    @GetMapping(ApiVersion.PREFIX + "/uc/ciba")
    public OauthViews.CibaPendingPage pending(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @CurrentUser UserInfo currentUser) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        CibaViews.PendingPage pending = cibaService.pending(currentUser.getId(), safePage, safeSize);
        List<OauthViews.CibaApproval> items = pending.items().stream()
                .map(item -> new OauthViews.CibaApproval(
                        item.authReqId(),
                        item.clientId(),
                        clientName(item.clientId()),
                        item.scopes(),
                        item.bindingMessage(),
                        item.status()))
                .toList();
        return new OauthViews.CibaPendingPage(items, pending.page(), pending.size(), pending.total());
    }

    @Operation(summary = "CIBA 认证请求确认", operationId = "oauthCibaSubmit")
    @PostMapping(ApiVersion.PREFIX + "/uc/ciba")
    public CibaViews.Decision submit(
            @Valid @RequestBody OauthViews.CibaApprovalSubmit body,
            @CurrentUser UserInfo currentUser) {
        return cibaService.decide(currentUser.getId(), body.authReqId(), body.approve());
    }

    private String clientName(String clientId) {
        Apps app = appsService.get(clientId, true);
        // Legacy clients can exist without an application row.
        return app == null ? clientId : app.getAppName();
    }
}