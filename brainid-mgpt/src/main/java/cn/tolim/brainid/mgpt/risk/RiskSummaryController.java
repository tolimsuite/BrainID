package cn.tolim.brainid.mgpt.risk;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/dashboard")
public class RiskSummaryController {

    private final LoginRiskApplicationService loginRiskApplicationService;

    public RiskSummaryController(LoginRiskApplicationService loginRiskApplicationService) {
        this.loginRiskApplicationService = loginRiskApplicationService;
    }

    @Operation(summary = "查询登录风险概览")
    @GetMapping("/risk-summary")
    public RiskViews.RiskSummary riskSummary(@CurrentUser UserInfo currentUser) {
        return loginRiskApplicationService.summary(currentUser);
    }
}