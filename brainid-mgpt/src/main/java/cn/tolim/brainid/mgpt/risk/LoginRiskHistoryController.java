package cn.tolim.brainid.mgpt.risk;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.mgpt.support.PageResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/historys")
public class LoginRiskHistoryController {

    private final LoginRiskApplicationService loginRiskApplicationService;

    public LoginRiskHistoryController(LoginRiskApplicationService loginRiskApplicationService) {
        this.loginRiskApplicationService = loginRiskApplicationService;
    }

    @Operation(summary = "分页查询登录风险历史")
    @GetMapping("/loginRisk")
    public PageResult<RiskViews.LoginRisk> loginRisk(
            @ModelAttribute RiskViews.LoginRiskQuery query,
            @CurrentUser UserInfo currentUser) {
        return loginRiskApplicationService.history(query, currentUser);
    }
}