package cn.tolim.brainid.sso.interactive;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class ForceLogoutController {

    private final SessionManager sessionManager;
    private final SignService signService;

    public ForceLogoutController(SessionManager sessionManager, SignService signService) {
        this.sessionManager = sessionManager;
        this.signService = signService;
    }

    @GetMapping(ApiVersion.PREFIX + "/force/logout")
    public String logout(HttpServletRequest request,
                         @CurrentUser UserInfo currentUser) {
        if (currentUser != null) {
            if (currentUser.getSessionId() != null
                    && !currentUser.getSessionId().isBlank()) {
                sessionManager.terminate(currentUser.getSessionId(),
                        currentUser.getId(), currentUser.getUsername());
            }
            signService.clearRememberMe(currentUser);
        }
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        return "redirect:" + ApiVersion.PREFIX + "/sign/login/get";
    }
}
