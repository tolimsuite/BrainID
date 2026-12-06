package cn.tolim.brainid.communal.authentication.core.session;

import cn.tolim.brainid.communal.data.history.entity.HistoryLogin;

import java.time.LocalDateTime;
import java.util.List;

public interface SessionManager {

    public void create(String sessionId, Session session);

    public Session remove(String sessionId);

    public Session get(String sessionId);

    public Session refresh(String sessionId, LocalDateTime refreshTime);

    public Session refresh(String sessionId);

    public List<HistoryLogin> querySessions(Integer category);

    public List<Session> activeSessions(String userId);

    public int getValiditySeconds();

    public void terminate(String sessionId, String userId, String username);

    public void visited(String sessionId, VisitedDto visited);

    public void createTwoFactor(String sessionId, Session session);

    public Session removeTwoFactor(String sessionId);

    public Session getTwoFactor(String sessionId);
}
