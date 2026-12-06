package cn.tolim.brainid.mgpt.dashboard;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/dashboard")
public class SecurityDashboardController {

    private final SecurityDashboardApplicationService securityDashboardApplicationService;

    public SecurityDashboardController(
            SecurityDashboardApplicationService securityDashboardApplicationService) {
        this.securityDashboardApplicationService = securityDashboardApplicationService;
    }

    @Operation(summary = "查询安全看板报表")
    @GetMapping("/security")
    public SecurityDashboardViews.SecurityReport security(
            @CurrentUser UserInfo currentUser) {
        return securityDashboardApplicationService.security(currentUser);
    }

    @Operation(summary = "查询安全里程碑")
    @GetMapping("/milestones")
    public List<Milestone> milestones(@CurrentUser UserInfo currentUser) {
        return securityDashboardApplicationService.milestones(currentUser);
    }
}