package cn.tolim.brainid.mgpt.dashboard;

import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@SecurityRequirement(name = "bearerAuth")
@RestController
public class DashboardController {

    private final DashboardApplicationService dashboardApplicationService;

    public DashboardController(DashboardApplicationService dashboardApplicationService) {
        this.dashboardApplicationService = dashboardApplicationService;
    }

    @Operation(summary = "查询管理控制台概览")
    @GetMapping("/dashboard")
    public ApiEnvelope<DashboardViews.Dashboard> dashboard(
            @CurrentUser UserInfo currentUser) {
        return ApiEnvelope.success(dashboardApplicationService.dashboard(currentUser));
    }
}
