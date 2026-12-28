package cn.tolim.brainid.oapi.sdk.store;

import cn.tolim.brainid.oapi.sdk.model.Session;

/** Storage abstraction for local application sessions. */
public interface SessionStore {
    void save(Session session);

    Session findById(String sessionId);

    void deleteById(String sessionId);

    int deleteBySid(String sid);

    int deleteBySubject(String subject);
}
