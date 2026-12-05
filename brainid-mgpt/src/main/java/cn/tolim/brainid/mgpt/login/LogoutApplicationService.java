package cn.tolim.brainid.mgpt.login;

import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.springframework.stereotype.Service;

@Service
public class LogoutApplicationService {

    private final SessionManager sessionManager;

    public LogoutApplicationService(SessionManager sessionManager) {
        this.sessionManager = sessionManager;
    }

    public void logout(UserInfo currentUser) {
        if (currentUser == null
                || currentUser.getSessionId() == null
                || currentUser.getSessionId().isBlank()) {
            return;
        }
        sessionManager.terminate(currentUser.getSessionId(),
                currentUser.getId(), currentUser.getUsername());
    }
}