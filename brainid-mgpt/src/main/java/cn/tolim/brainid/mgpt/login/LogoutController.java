package cn.tolim.brainid.mgpt.login;

import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LogoutController {

    private final LogoutApplicationService logoutApplicationService;

    public LogoutController(LogoutApplicationService logoutApplicationService) {
        this.logoutApplicationService = logoutApplicationService;
    }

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
