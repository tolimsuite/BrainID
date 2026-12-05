package cn.tolim.brainid.communal.authentication.core.session.impl;

import cn.tolim.brainid.communal.authentication.core.session.Session;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.authentication.core.session.VisitedDto;
import cn.tolim.brainid.communal.data.history.entity.HistoryLogin;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

public class InMemorySessionManager implements SessionManager {
    static final long CACHE_MAXIMUM_SIZE = 2000000;
    private static final Logger _logger = LoggerFactory.getLogger(InMemorySessionManager.class);
    protected int validitySeconds = 60 * 30;

    Cache<String, Session> sessionStore;

    Cache<String, Session> sessionTwoFactorStore;

    public InMemorySessionManager(int validitySeconds) {
        super();
        this.validitySeconds = validitySeconds;
        if (validitySeconds > 0) {
            sessionStore =
                    Caffeine.newBuilder()
                            .expireAfterWrite(validitySeconds, TimeUnit.SECONDS)
                            .maximumSize(CACHE_MAXIMUM_SIZE)
                            .build();
        } else {
            sessionStore = Caffeine.newBuilder()
                    .expireAfterWrite(10, TimeUnit.MINUTES)
                    .maximumSize(CACHE_MAXIMUM_SIZE)
                    .build();
        }

        sessionTwoFactorStore = Caffeine.newBuilder()
                .expireAfterWrite(10, TimeUnit.MINUTES)
                .maximumSize(CACHE_MAXIMUM_SIZE)
                .build();
    }

    @Override
    public void create(String sessionId, Session session) {
        session.setExpiredTime(session.getLastAccessTime().plusSeconds(validitySeconds));
        sessionStore.put(sessionId, session);
    }

    @Override
    public Session remove(String sessionId) {
        Session session = sessionStore.getIfPresent(sessionId);
        sessionStore.invalidate(sessionId);
        return session;
    }

    @Override
    public Session get(String sessionId) {
        Session session = sessionStore.getIfPresent(sessionId);
        return session;
    }

    @Override
    public Session refresh(String sessionId, LocalDateTime refreshTime) {
        Session session = get(sessionId);
        if (session != null) {
            _logger.debug("refresh session Id {} at refreshTime {}", sessionId, refreshTime);
            session.setLastAccessTime(refreshTime);
            create(sessionId, session);
        }
        return session;
    }

    @Override
    public Session refresh(String sessionId) {
        Session session = get(sessionId);

        if (session != null) {
            LocalDateTime currentTime = LocalDateTime.now();
            _logger.debug("refresh session Id {} at time {}", sessionId, currentTime);
            session.setLastAccessTime(currentTime);
            create(sessionId, session);
        }
        return session;
    }

    @Override
    public int getValiditySeconds() {
        return validitySeconds;
    }

    @Override
    public List<HistoryLogin> querySessions(Integer category) {
        return List.of();
    }

    @Override
    public void terminate(String sessionId, String userId, String username) {
        sessionStore.invalidate(sessionId);
        sessionTwoFactorStore.invalidate(sessionId);
    }

    @Override
    public void terminateAll(String userId) {
        if (userId == null || userId.isBlank()) {
            return;
        }
        for (String sessionId : findUserSessionIds(userId, null)) {
            terminate(sessionId, userId, null);
        }
    }

    public List<String> findUserSessionIds(String userId, String excludeSessionId) {
        if (userId == null || userId.isBlank()) {
            return List.of();
        }
        return sessionStore.asMap().entrySet().stream()
                .filter(entry -> !entry.getKey().equals(excludeSessionId))
                .filter(entry -> userId.equals(entry.getValue().getUserId()))
                .map(java.util.Map.Entry::getKey)
                .toList();
    }

    @Override
    public void visited(String sessionId, VisitedDto visited) {
        Session session = this.get(sessionId);
        if (session != null) {
            session.visited(visited);
            this.create(sessionId, session);
            _logger.debug("session {} store visited  {} .", sessionId, visited);
        }
    }

    @Override
    public void createTwoFactor(String sessionId, Session session) {
        session.setExpiredTime(session.getLastAccessTime().plusSeconds(validitySeconds));
        sessionTwoFactorStore.put(sessionId, session);
    }

    @Override
    public Session removeTwoFactor(String sessionId) {
        Session session = sessionTwoFactorStore.getIfPresent(sessionId);
        sessionTwoFactorStore.invalidate(sessionId);
        return session;
    }

    @Override
    public Session getTwoFactor(String sessionId) {
        Session session = sessionTwoFactorStore.getIfPresent(sessionId);
        return session;
    }

}
