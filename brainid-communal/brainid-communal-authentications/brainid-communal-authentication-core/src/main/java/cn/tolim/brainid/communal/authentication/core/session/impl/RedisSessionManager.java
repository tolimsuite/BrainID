package cn.tolim.brainid.communal.authentication.core.session.impl;

import cn.tolim.brainid.communal.authentication.core.jwt.RedisRefreshTokenRegistry;
import cn.tolim.brainid.communal.authentication.core.session.Session;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.authentication.core.session.VisitedDto;
import cn.tolim.brainid.communal.core.util.bean.ObjectTransformer;
import cn.tolim.brainid.communal.data.history.entity.HistoryLogin;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnection;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import redis.clients.jedis.Jedis;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

public class RedisSessionManager implements SessionManager {
    public static final String PREFIX = "brainid:session:";
    public static final String PREFIX_TWOFACTOR = "brainid:session:twofactor:%s";
    public static final String PREFIX_USER_INDEX = "brainid:session:user:";
    private static final Logger _logger = LoggerFactory.getLogger(RedisSessionManager.class);
    private static final int USER_INDEX_TTL_SECONDS = 30 * 24 * 60 * 60;
    protected int validitySeconds = 60 * 30;
    int twoFactorValidity = 10 * 60;
    RedisConnectionFactory connectionFactory;

    public RedisSessionManager(
            RedisConnectionFactory connectionFactory,
            int validitySeconds) {
        super();
        this.connectionFactory = connectionFactory;
        this.validitySeconds = validitySeconds;
    }

    public RedisSessionManager() {

    }

    public String getKey(String sessionId) {
        return PREFIX + sessionId;
    }

    public void setConnectionFactory(RedisConnectionFactory connectionFactory) {
        this.connectionFactory = connectionFactory;
    }

    @Override
    public void create(String sessionId, Session session) {
        _logger.debug("store session key {} .", sessionId);
        session.setExpiredTime(session.getLastAccessTime().plusSeconds(validitySeconds));
        RedisConnection conn = connectionFactory.getConnection();
        _logger.trace("store session {} ...", sessionId);
        conn.setexObject(getKey(sessionId), validitySeconds, session);
        _logger.debug("store session {} successful .", sessionId);
        _logger.trace("close conn ...");
        conn.close();
        _logger.trace("close conn successful .");
        registerUserIndex(session);
    }

    @Override
    public Session remove(String sessionId) {
        RedisConnection conn = connectionFactory.getConnection();
        Session ticket = conn.getObject(getKey(sessionId));
        conn.delete(getKey(sessionId));
        conn.delete(RedisRefreshTokenRegistry.KEY_PREFIX + sessionId);
        conn.close();
        removeUserIndex(ticket);
        return ticket;
    }

    @Override
    public Session get(String sessionId) {
        RedisConnection conn = connectionFactory.getConnection();
        Session session = conn.getObject(getKey(sessionId));
        conn.close();
        return session;
    }

    @Override
    public int getValiditySeconds() {
        return validitySeconds;
    }

    public void setValiditySeconds(int validitySeconds) {
        this.validitySeconds = validitySeconds;
    }

    @Override
    public Session refresh(String sessionId, LocalDateTime refreshTime) {
        Session session = get(sessionId);
        if (session != null) {
            _logger.debug("refresh session Id {} at {}", sessionId, refreshTime);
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
    public List<HistoryLogin> querySessions(Integer category) {
        return List.of();
    }

    public String formatUserIndexKey(String userId) {
        return PREFIX_USER_INDEX + userId;
    }

    @Override
    public List<Session> activeSessions(String userId) {
        List<Session> sessions = new ArrayList<>();
        try (Jedis jedis = connectionFactory.open()) {
            String indexKey = formatUserIndexKey(userId);
            for (String sessionId : jedis.zrange(indexKey, 0, -1)) {
                Session session = readSession(jedis, getKey(sessionId));
                if (session == null) {
                    jedis.zrem(indexKey, sessionId);
                } else {
                    sessions.add(session);
                }
            }
        }
        return sessions;
    }

    private void registerUserIndex(Session session) {
        String userId = session.getUserId();
        if (userId == null) {
            return;
        }
        try (Jedis jedis = connectionFactory.open()) {
            String indexKey = formatUserIndexKey(userId);
            jedis.zadd(indexKey, session.getStartTimestamp().toInstant(ZoneOffset.UTC).toEpochMilli(),
                    session.getId());
            jedis.expire(indexKey, USER_INDEX_TTL_SECONDS);
        }
    }

    private void removeUserIndex(Session session) {
        String userId = session == null ? null : session.getUserId();
        if (userId == null) {
            return;
        }
        try (Jedis jedis = connectionFactory.open()) {
            jedis.zrem(formatUserIndexKey(userId), session.getId());
        }
    }

    @Override
    public void terminate(String sessionId, String userId, String username) {
        remove(sessionId);
        removeTwoFactor(sessionId);
    }

    private Session readSession(Jedis jedis, String key) {
        String value = jedis.get(key);
        if (value == null) {
            return null;
        }
        try {
            return ObjectTransformer.deserialize(value);
        } catch (RuntimeException exception) {
            _logger.warn("Session value at {} could not be deserialized", key, exception);
            return null;
        }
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

    public String formatTwoFactorKey(String sessionId) {
        return PREFIX_TWOFACTOR.formatted(sessionId);
    }

    @Override
    public void createTwoFactor(String sessionId, Session session) {
        session.setExpiredTime(session.getLastAccessTime().plusSeconds(validitySeconds));
        RedisConnection conn = connectionFactory.getConnection();
        conn.setexObject(formatTwoFactorKey(sessionId), twoFactorValidity, session);
        conn.close();

    }

    @Override
    public Session removeTwoFactor(String sessionId) {
        RedisConnection conn = connectionFactory.getConnection();
        Session ticket = conn.getObject(formatTwoFactorKey(sessionId));
        conn.delete(formatTwoFactorKey(sessionId));
        conn.close();
        return ticket;
    }

    @Override
    public Session getTwoFactor(String sessionId) {
        RedisConnection conn = connectionFactory.getConnection();
        Session session = conn.getObject(formatTwoFactorKey(sessionId));
        conn.close();
        return session;
    }

}
