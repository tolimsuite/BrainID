package cn.tolim.brainid.communal.authentication.core.session.impl;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.session.Session;
import cn.tolim.brainid.communal.core.util.bean.ObjectTransformer;
import cn.tolim.brainid.communal.data.history.entity.HistoryLogin;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnection;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.params.ScanParams;
import redis.clients.jedis.resps.ScanResult;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SessionManagerImplTest {

    @Test
    void redisPersistenceSharesCreatedSessionsAcrossInstances() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        RedisConnectionFactory connectionFactory = mock(RedisConnectionFactory.class);
        RedisConnection connection = mock(RedisConnection.class);
        when(connectionFactory.getConnection()).thenReturn(connection);
        SessionManagerImpl writer = new SessionManagerImpl(
                2, jdbcTemplate, connectionFactory, 60);
        Session session = new Session("session-1");

        writer.create("session-1", session);

        verify(connection).setexObject("brainid:session:session-1", 60, session);
        verify(connection, atLeastOnce()).close();

        when(connection.getObject("brainid:session:session-1")).thenReturn(session);
        SessionManagerImpl reader = new SessionManagerImpl(
                2, jdbcTemplate, connectionFactory, 60);
        assertThat(reader.get("session-1")).isSameAs(session);
    }

    @Test
    void terminatesTargetSessionUsingHistoryOwnerInsteadOfCaller() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        HistoryLogin target = new HistoryLogin();
        target.setUserId("target-user");
        target.setUsername("target");
        when(jdbcTemplate.query(
                contains("from brainid_history_login where sessionid = ?"),
                any(RowMapper.class),
                eq("target-session")))
                .thenReturn(List.of(target));
        SessionManagerImpl manager = new SessionManagerImpl(
                0, jdbcTemplate, null, 60);

        manager.terminate("target-session", "admin-user", "admin");

        ArgumentCaptor<Object[]> profileArgs = ArgumentCaptor.forClass(Object[].class);
        verify(jdbcTemplate).update(
                contains("update brainid_userinfo"),
                profileArgs.capture(),
                any(int[].class));
        assertThat(profileArgs.getValue()[1]).isEqualTo("target-user");
        verify(jdbcTemplate).update(
                contains("update brainid_history_login set logouttime"),
                any(Object[].class),
                any(int[].class));
    }

    @Test
    void creatingSecondSessionTerminatesTheFirstForTheSameUser() {
        JdbcTemplate jdbcTemplate = emptyHistoryJdbcTemplate();
        SessionManagerImpl manager = new SessionManagerImpl(
                0, jdbcTemplate, null, 60);
        Session first = session("session-1", "user-1", "alice");
        Session second = session("session-2", "user-1", "alice");

        manager.create("session-1", first);
        manager.create("session-2", second);

        assertThat(manager.get("session-1")).isNull();
        assertThat(manager.get("session-2")).isSameAs(second);
    }

    @Test
    void creatingSecondSessionKeepsOtherUsersSignedIn() {
        JdbcTemplate jdbcTemplate = emptyHistoryJdbcTemplate();
        SessionManagerImpl manager = new SessionManagerImpl(
                0, jdbcTemplate, null, 60);
        Session alice = session("alice-session", "user-1", "alice");
        Session bob = session("bob-session", "user-2", "bob");

        manager.create("alice-session", alice);
        manager.create("bob-session", bob);

        assertThat(manager.get("alice-session")).isSameAs(alice);
        assertThat(manager.get("bob-session")).isSameAs(bob);
    }

    @Test
    void terminateAllEndsOnlyTheTargetUsersSessions() {
        JdbcTemplate jdbcTemplate = emptyHistoryJdbcTemplate();
        SessionManagerImpl manager = new SessionManagerImpl(
                0, jdbcTemplate, null, 60);
        manager.create("alice-session", session("alice-session", "user-1", "alice"));
        manager.create("bob-session", session("bob-session", "user-2", "bob"));

        manager.terminateAll("user-1");

        assertThat(manager.get("alice-session")).isNull();
        assertThat(manager.get("bob-session")).isNotNull();
    }

    @Test
    void redisScanFindsOnlyTargetUserSessionKeys() {
        RedisConnectionFactory connectionFactory = mock(RedisConnectionFactory.class);
        Jedis jedis = mock(Jedis.class);
        when(connectionFactory.open()).thenReturn(jedis);
        ScanResult<String> page = new ScanResult<>(
                ScanParams.SCAN_POINTER_START,
                List.of("brainid:session:session-1", "brainid:session:session-2",
                        "brainid:session:twofactor:session-3"));
        when(jedis.scan(eq(ScanParams.SCAN_POINTER_START), any(ScanParams.class)))
                .thenReturn(page);
        when(jedis.get("brainid:session:session-1"))
                .thenReturn(ObjectTransformer.serialize(
                        session("session-1", "user-1", "alice")));
        when(jedis.get("brainid:session:session-2"))
                .thenReturn(ObjectTransformer.serialize(
                        session("session-2", "user-2", "bob")));
        RedisSessionManager manager = new RedisSessionManager(connectionFactory, 60);

        List<String> sessionIds = manager.findUserSessionIds("user-1", null);

        assertThat(sessionIds).containsExactly("session-1");
    }

    private JdbcTemplate emptyHistoryJdbcTemplate() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        when(jdbcTemplate.query(any(String.class), any(RowMapper.class), any(Object[].class)))
                .thenReturn(List.of());
        return jdbcTemplate;
    }

    private Session session(String sessionId, String userId, String username) {
        UserInfo userInfo = new UserInfo();
        userInfo.setId(userId);
        userInfo.setUsername(username);
        SignPrincipal principal = new SignPrincipal(userInfo);
        principal.setSessionId(sessionId);
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(principal, "", List.of());
        return new Session(sessionId, authentication);
    }

    @Test
    void doesNotOfflineCallerWhenTargetHistoryIsMissing() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        when(jdbcTemplate.query(
                contains("from brainid_history_login where sessionid = ?"),
                any(RowMapper.class),
                eq("missing-session")))
                .thenReturn(List.of());
        SessionManagerImpl manager = new SessionManagerImpl(
                0, jdbcTemplate, null, 60);

        manager.terminate("missing-session", "admin-user", "admin");

        verify(jdbcTemplate, never()).update(
                contains("update brainid_userinfo"),
                any(Object[].class),
                any(int[].class));
        verify(jdbcTemplate).update(
                contains("update brainid_history_login set logouttime"),
                any(Object[].class),
                any(int[].class));
    }
}
