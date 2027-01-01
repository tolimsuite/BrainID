package cn.tolim.brainid.oapi.sdk.store;

import cn.tolim.brainid.oapi.sdk.error.StorageError;
import cn.tolim.brainid.oapi.sdk.model.Session;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Thread-safe in-memory session store. */
public class InMemorySessionStore implements SessionStore {
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();

    @Override
    public void save(Session session) {
        if (session == null || session.getSessionId() == null || session.getSessionId().isEmpty()) {
            throw new StorageError("invalid session");
        }
        sessions.put(session.getSessionId(), session);
    }

    @Override
    public Session findById(String sessionId) {
        if (sessionId == null) {
            return null;
        }
        return sessions.get(sessionId);
    }

    @Override
    public void deleteById(String sessionId) {
        if (sessionId != null) {
            sessions.remove(sessionId);
        }
    }

    @Override
    public int deleteBySid(String sid) {
        if (sid == null || sid.isEmpty()) {
            return 0;
        }
        int deleted = 0;
        for (Map.Entry<String, Session> entry : sessions.entrySet()) {
            Session session = entry.getValue();
            if (sid.equals(session.getSid()) && sessions.remove(entry.getKey(), session)) {
                deleted++;
            }
        }
        return deleted;
    }

    @Override
    public int deleteBySubject(String subject) {
        if (subject == null || subject.isEmpty()) {
            return 0;
        }
        int deleted = 0;
        for (Map.Entry<String, Session> entry : sessions.entrySet()) {
            Session session = entry.getValue();
            if (session.subjectAliases().contains(subject)
                    && sessions.remove(entry.getKey(), session)) {
                deleted++;
            }
        }
        return deleted;
    }
}
