package cn.tolim.brainid.communal.authentication.core.session.impl;

import cn.tolim.brainid.communal.authentication.core.session.Session;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.authentication.core.session.VisitedDto;
import cn.tolim.brainid.communal.authentication.core.session.policy.SessionPolicy;
import cn.tolim.brainid.communal.authentication.core.session.policy.SessionPolicyProvider;
import cn.tolim.brainid.communal.authentication.core.session.policy.SessionPolicyStore;
import cn.tolim.brainid.communal.core.constant.database.ConstsPersistence;
import cn.tolim.brainid.communal.data.history.entity.HistoryLogin;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class SessionManagerImpl implements SessionManager {
    private static final Logger _logger = LoggerFactory.getLogger(SessionManagerImpl.class);

    static final int DEFAULT_MAX_CONCURRENT = 5;
    static final int DEFAULT_IDLE_TIMEOUT_SECONDS = 1800;
    static final int DEFAULT_ABSOLUTE_TIMEOUT_SECONDS = 28800;

    private static final String DEFAULT_DEFAULT_SELECT_STATEMENT =
            "select id,sessionid,userId,username,displayname,logintime from brainid_history_login where sessionstatus = 1";

    private static final String LOGOUT_USERINFO_UPDATE_STATEMENT =
            "update brainid_userinfo set lastlogofftime = ? , online = " + UserInfo.ONLINE.OFFLINE + "  where id = ?";

    private static final String HISTORY_LOGOUT_UPDATE_STATEMENT =
            "update brainid_history_login set logouttime = ? ,sessionstatus = 7 where  sessionid = ?";

    private static final String ACTIVE_SESSION_SELECT_STATEMENT =
            "select userid,username from brainid_history_login where sessionid = ? and sessionstatus = 1 limit 1";

    private static final String NO_SESSION_UPDATE_STATEMENT =
            "update brainid_history_login set sessionstatus = 7 where sessionstatus = 1 and (sessionid is null or sessionid = '')";

    private JdbcTemplate jdbcTemplate;

    private InMemorySessionManager inMemorySessionManager;

    private RedisSessionManager redisSessionManager;

    private boolean isRedis = false;

    private int validitySeconds;

    private SessionPolicyProvider policyProvider;

    public SessionManagerImpl(int persistence,
                              JdbcTemplate jdbcTemplate,
                              RedisConnectionFactory redisConnFactory,
                              int validitySeconds) {
        this(persistence, jdbcTemplate, redisConnFactory, validitySeconds,
                new SessionPolicyProvider(new SessionPolicyStore(jdbcTemplate),
                        DEFAULT_MAX_CONCURRENT, DEFAULT_IDLE_TIMEOUT_SECONDS,
                        DEFAULT_ABSOLUTE_TIMEOUT_SECONDS));
    }

    public SessionManagerImpl(int persistence,
                              JdbcTemplate jdbcTemplate,
                              RedisConnectionFactory redisConnFactory,
                              int validitySeconds,
                              SessionPolicyProvider policyProvider) {
        this.validitySeconds = validitySeconds;
        this.jdbcTemplate = jdbcTemplate;
        this.policyProvider = policyProvider;
        this.inMemorySessionManager =
                new InMemorySessionManager(validitySeconds);
        _logger.debug("InMemorySessionManager");
        if (persistence == ConstsPersistence.REDIS) {
            isRedis = true;
            this.redisSessionManager =
                    new RedisSessionManager(redisConnFactory, validitySeconds);
            _logger.debug("RedisSessionManager");
        }
    }

    @Override
    public void create(String sessionId, Session session) {
        enforceConcurrencyPolicy(session);
        inMemorySessionManager.create(sessionId, session);
        if (isRedis) {
            redisSessionManager.create(sessionId, session);
        }
    }

    private void enforceConcurrencyPolicy(Session session) {
        String userId = session.getUserId();
        if (userId == null) {
            return;
        }
        SessionPolicy policy = policyProvider.policy(session.getInstId());
        if (!policy.enforcesConcurrency()) {
            return;
        }
        List<Session> others = activeSessions(userId).stream()
                .filter(active -> !active.getId().equals(session.getId()))
                .sorted(Comparator.comparing(Session::getStartTimestamp))
                .toList();
        int excess = others.size() - (policy.maxConcurrent() - 1);
        if (excess <= 0) {
            return;
        }
        for (Session evicted : others.subList(0, excess)) {
            _logger.info("Evicting the oldest session of user {} because the concurrent session"
                    + " limit {} was reached", userId, policy.maxConcurrent());
            remove(evicted.getId());
            sessionLogoff(evicted.getId(), new Timestamp(System.currentTimeMillis()));
        }
    }

    @Override
    public Session remove(String sessionId) {
        Session session = inMemorySessionManager.remove(sessionId);
        if (isRedis) {
            session = redisSessionManager.remove(sessionId);
        }
        return session;
    }

    @Override
    public Session get(String sessionId) {
        Session session = inMemorySessionManager.get(sessionId);
        if (session == null && isRedis) {
            session = redisSessionManager.get(sessionId);
        }
        if (session == null || !isActive(session)) {
            return null;
        }
        return session;
    }

    @Override
    public Session refresh(String sessionId, LocalDateTime refreshTime) {
        if (get(sessionId) == null) {
            return null;
        }
        Session session = null;
        if (isRedis) {
            session = redisSessionManager.refresh(sessionId, refreshTime);
            if (session != null) {
                inMemorySessionManager.create(sessionId, session);
            }
        } else {
            session = inMemorySessionManager.refresh(sessionId, refreshTime);
        }
        return session;
    }

    @Override
    public Session refresh(String sessionId) {
        if (get(sessionId) == null) {
            return null;
        }
        Session session = null;
        if (isRedis) {
            session = redisSessionManager.refresh(sessionId);
            inMemorySessionManager.remove(sessionId);
            if (session != null) {
                inMemorySessionManager.create(sessionId, session);
            }
        } else {
            session = inMemorySessionManager.refresh(sessionId);
        }

        return session;
    }

    @Override
    public List<Session> activeSessions(String userId) {
        List<Session> candidates = isRedis
                ? redisSessionManager.activeSessions(userId)
                : inMemorySessionManager.activeSessions(userId);
        List<Session> active = new ArrayList<>(candidates.size());
        for (Session session : candidates) {
            if (isActive(session)) {
                active.add(session);
            }
        }
        return active;
    }

    private boolean isActive(Session session) {
        SessionPolicy policy = policyProvider.policy(session.getInstId());
        LocalDateTime now = LocalDateTime.now();
        if (policy.enforcesAbsoluteTimeout()
                && !session.getStartTimestamp()
                .plusSeconds(policy.absoluteTimeoutSeconds()).isAfter(now)) {
            expire(session, "absolute time limit");
            return false;
        }
        if (policy.enforcesIdleTimeout()
                && !session.getLastAccessTime()
                .plusSeconds(policy.idleTimeoutSeconds()).isAfter(now)) {
            expire(session, "idle time limit");
            return false;
        }
        return true;
    }

    private void expire(Session session, String limit) {
        _logger.info("Terminating the session of user {} because the {} was reached",
                session.getUserId(), limit);
        remove(session.getId());
        sessionLogoff(session.getId(), new Timestamp(System.currentTimeMillis()));
    }

    @Override
    public List<HistoryLogin> querySessions(Integer category) {
        jdbcTemplate.execute(NO_SESSION_UPDATE_STATEMENT);
        String sessionSql = DEFAULT_DEFAULT_SELECT_STATEMENT;
        if (!isRedis) {
            sessionSql = sessionSql + " and category = " + category;
        }
        _logger.trace("sessionSql {} ", sessionSql);
        List<HistoryLogin> listSessions = jdbcTemplate.query(
                sessionSql,
                new OnlineTicketRowMapper());
        return listSessions;
    }

    private void profileLastLogoffTime(String userId, Timestamp lastLogoffTime) {
        _logger.trace("userId {} , lastlogofftime {}", userId, lastLogoffTime);
        jdbcTemplate.update(LOGOUT_USERINFO_UPDATE_STATEMENT,
                new Object[]{lastLogoffTime, userId},
                new int[]{Types.TIMESTAMP, Types.VARCHAR});
    }

    private void sessionLogoff(String sessionId, Timestamp lastLogoffTime) {
        _logger.trace("sessionId {} , lastlogofftime {}", sessionId, lastLogoffTime);
        jdbcTemplate.update(HISTORY_LOGOUT_UPDATE_STATEMENT,
                new Object[]{lastLogoffTime, sessionId},
                new int[]{Types.TIMESTAMP, Types.VARCHAR});
    }

    @Override
    public void terminate(String sessionId, String userId, String username) {
        Timestamp lastLogoffTime = new Timestamp(System.currentTimeMillis());
        HistoryLogin target = findActiveSession(sessionId);
        String targetUserId = target == null ? null : target.getUserId();
        String targetUsername = target == null ? username : target.getUsername();
        _logger.trace("{} user {} terminate session {} .",
                lastLogoffTime, targetUsername, sessionId);
        if (StringUtils.isNotBlank(targetUserId)) {
            this.profileLastLogoffTime(targetUserId, lastLogoffTime);
        }
        this.sessionLogoff(sessionId, lastLogoffTime);
        this.remove(sessionId);
        this.removeTwoFactor(sessionId);
    }

    private HistoryLogin findActiveSession(String sessionId) {
        List<HistoryLogin> sessions = jdbcTemplate.query(
                ACTIVE_SESSION_SELECT_STATEMENT,
                (rs, rowNum) -> {
                    HistoryLogin history = new HistoryLogin();
                    history.setUserId(rs.getString("userid"));
                    history.setUsername(rs.getString("username"));
                    return history;
                },
                sessionId);
        return sessions.isEmpty() ? null : sessions.get(0);
    }

    @Override
    public int getValiditySeconds() {
        return validitySeconds;
    }

    @Override
    public void visited(String sessionId, VisitedDto visited) {
        inMemorySessionManager.visited(sessionId, visited);
        if (isRedis) {
            redisSessionManager.visited(sessionId, visited);
        }
    }

    @Override
    public void createTwoFactor(String sessionId, Session session) {
        if (isRedis) {
            redisSessionManager.createTwoFactor(sessionId, session);
        } else {
            inMemorySessionManager.createTwoFactor(sessionId, session);
        }
    }

    @Override
    public Session removeTwoFactor(String sessionId) {
        Session session = null;
        if (isRedis) {
            session = redisSessionManager.removeTwoFactor(sessionId);
        } else {
            session = inMemorySessionManager.removeTwoFactor(sessionId);
        }
        return session;
    }

    @Override
    public Session getTwoFactor(String sessionId) {
        Session session = null;
        if (isRedis) {
            session = redisSessionManager.getTwoFactor(sessionId);
        } else {
            session = inMemorySessionManager.getTwoFactor(sessionId);
        }
        return session;
    }

    private final class OnlineTicketRowMapper implements RowMapper<HistoryLogin> {
        @Override
        public HistoryLogin mapRow(ResultSet rs, int rowNum)
                throws SQLException {
            HistoryLogin history = new HistoryLogin();
            history.setId(rs.getString(1));
            history.setSessionId(rs.getString(2));
            history.setUserId(rs.getString(3));
            history.setUsername(rs.getString(4));
            history.setDisplayName(rs.getString(5));
            history.setLoginTime(rs.getTimestamp(6));
            return history;
        }
    }
}