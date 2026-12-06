package cn.tolim.brainid.mgpt.login;

import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@SecurityRequirement(name = "bearerAuth")
@RestController
public class LogoutController {

    private final LogoutApplicationService logoutApplicationService;

    public LogoutController(LogoutApplicationService logoutApplicationService) {
        this.logoutApplicationService = logoutApplicationService;
    }

    @Operation(summary = "退出登录")
    @PostMapping("/logout")
    public ApiEnvelope<Void> logout(HttpServletRequest request,
                                    @CurrentUser UserInfo currentUser) {
        logoutApplicationService.logout(currentUser);
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        return ApiEnvelope.success();
    }
}
