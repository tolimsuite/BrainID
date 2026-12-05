package cn.tolim.brainid.mgpt.dashboard;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/dashboard")
public class SecurityDashboardController {

    private final SecurityDashboardApplicationService securityDashboardApplicationService;

    public SecurityDashboardController(
            SecurityDashboardApplicationService securityDashboardApplicationService) {
        this.securityDashboardApplicationService = securityDashboardApplicationService;
    }

    @GetMapping("/security")
    public SecurityDashboardViews.SecurityReport security(
            @CurrentUser UserInfo currentUser) {
        return securityDashboardApplicationService.security(currentUser);
    }

    @GetMapping("/milestones")
    public List<Milestone> milestones(@CurrentUser UserInfo currentUser) {
        return securityDashboardApplicationService.milestones(currentUser);
    }
}