package cn.tolim.brainid.communal.authentication.core.session.impl;

import cn.tolim.brainid.communal.authentication.core.session.Session;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.authentication.core.session.VisitedDto;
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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class SessionManagerImpl implements SessionManager {
    private static final Logger _logger = LoggerFactory.getLogger(SessionManagerImpl.class);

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

    public SessionManagerImpl(int persistence,
                              JdbcTemplate jdbcTemplate,
                              RedisConnectionFactory redisConnFactory,
                              int validitySeconds) {
        this.validitySeconds = validitySeconds;
        this.jdbcTemplate = jdbcTemplate;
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
        if (get(sessionId) == null) {
            String userId = session.getUserId();
            if (StringUtils.isNotBlank(userId)) {
                for (String previousSessionId : findUserSessionIds(userId, sessionId)) {
                    terminate(previousSessionId, userId, session.getUsername());
                }
            }
        }
        inMemorySessionManager.create(sessionId, session);
        if (isRedis) {
            redisSessionManager.create(sessionId, session);
        }
    }

    private Set<String> findUserSessionIds(String userId, String excludeSessionId) {
        Set<String> sessionIds = new LinkedHashSet<>(
                inMemorySessionManager.findUserSessionIds(userId, excludeSessionId));
        if (isRedis) {
            sessionIds.addAll(redisSessionManager.findUserSessionIds(userId, excludeSessionId));
        }
        sessionIds.remove(excludeSessionId);
        return sessionIds;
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
        return session;
    }

    @Override
    public Session refresh(String sessionId, LocalDateTime refreshTime) {
        Session session = null;
        if (isRedis) {
            session = redisSessionManager.refresh(sessionId, refreshTime);
            inMemorySessionManager.create(sessionId, session);
        } else {
            session = inMemorySessionManager.refresh(sessionId, refreshTime);
        }
        return session;
    }

    @Override
    public Session refresh(String sessionId) {
        Session session = null;
        if (isRedis) {
            session = redisSessionManager.refresh(sessionId);
            inMemorySessionManager.remove(sessionId);
            inMemorySessionManager.create(sessionId, session);
        } else {
            session = inMemorySessionManager.refresh(sessionId);
        }

        return session;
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

    @Override
    public void terminateAll(String userId) {
        if (StringUtils.isBlank(userId)) {
            return;
        }
        for (String sessionId : findUserSessionIds(userId, null)) {
            terminate(sessionId, userId, null);
        }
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
