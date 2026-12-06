package cn.tolim.brainid.communal.authentication.core.session.impl;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.session.Session;
import cn.tolim.brainid.communal.authentication.core.session.policy.SessionPolicyProvider;
import cn.tolim.brainid.communal.authentication.core.session.policy.SessionPolicyRecord;
import cn.tolim.brainid.communal.authentication.core.session.policy.SessionPolicyStore;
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

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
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
        when(connectionFactory.open()).thenReturn(mock(Jedis.class));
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
    void creatingSecondSessionKeepsTheFirstSessionActive() {
        JdbcTemplate jdbcTemplate = emptyHistoryJdbcTemplate();
        SessionManagerImpl manager = new SessionManagerImpl(
                0, jdbcTemplate, null, 60);
        Session first = session("session-1", "user-1", "alice");
        Session second = session("session-2", "user-1", "alice");

        manager.create("session-1", first);
        manager.create("session-2", second);

        assertThat(manager.get("session-1")).isSameAs(first);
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
    void refreshReturnsNullWhenTheSessionIsMissing() {
        JdbcTemplate jdbcTemplate = emptyHistoryJdbcTemplate();
        RedisConnectionFactory connectionFactory = mock(RedisConnectionFactory.class);
        RedisConnection connection = mock(RedisConnection.class);
        when(connectionFactory.getConnection()).thenReturn(connection);
        when(connection.getObject(org.mockito.ArgumentMatchers.anyString())).thenReturn(null);
        SessionManagerImpl manager = new SessionManagerImpl(
                2, jdbcTemplate, connectionFactory, 60);

        assertThat(manager.refresh("missing-session")).isNull();
        assertThat(manager.refresh("missing-session", java.time.LocalDateTime.now())).isNull();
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
        userInfo.setInstId("inst-1");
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

    @Test
    void evictsTheOldestSessionWhenTheConcurrencyLimitIsReached() {
        JdbcTemplate jdbcTemplate = emptyHistoryJdbcTemplate();
        SessionManagerImpl manager = new SessionManagerImpl(
                0, jdbcTemplate, null, 60, policyProvider(1));
        Session oldest = session("session-1", "user-1", "alice");
        oldest.setStartTimestamp(LocalDateTime.now().minusMinutes(10));
        Session newest = session("session-2", "user-1", "alice");
        newest.setStartTimestamp(LocalDateTime.now().minusMinutes(5));

        manager.create("session-1", oldest);
        manager.create("session-2", newest);

        assertThat(manager.get("session-1")).isNull();
        assertThat(manager.get("session-2")).isSameAs(newest);
        verify(jdbcTemplate).update(
                contains("update brainid_history_login set logouttime"),
                any(Object[].class),
                any(int[].class));
    }

    @Test
    void keepsAllSessionsWithinTheConcurrencyLimit() {
        JdbcTemplate jdbcTemplate = emptyHistoryJdbcTemplate();
        SessionManagerImpl manager = new SessionManagerImpl(
                0, jdbcTemplate, null, 60, policyProvider(2));
        Session first = session("session-1", "user-1", "alice");
        Session second = session("session-2", "user-1", "alice");

        manager.create("session-1", first);
        manager.create("session-2", second);

        assertThat(manager.get("session-1")).isSameAs(first);
        assertThat(manager.get("session-2")).isSameAs(second);
    }

    @Test
    void getRejectsAnIdleExpiredSessionAndEndsIt() {
        JdbcTemplate jdbcTemplate = emptyHistoryJdbcTemplate();
        SessionManagerImpl manager = new SessionManagerImpl(
                0, jdbcTemplate, null, 60);
        Session session = session("session-1", "user-1", "alice");
        session.setLastAccessTime(LocalDateTime.now().minusHours(2));
        manager.create("session-1", session);

        assertThat(manager.get("session-1")).isNull();
        assertThat(manager.get("session-1")).isNull();
        verify(jdbcTemplate).update(
                contains("update brainid_history_login set logouttime"),
                any(Object[].class),
                any(int[].class));
    }

    @Test
    void getRejectsASessionPastTheAbsoluteTimeLimit() {
        JdbcTemplate jdbcTemplate = emptyHistoryJdbcTemplate();
        SessionManagerImpl manager = new SessionManagerImpl(
                0, jdbcTemplate, null, 60);
        Session session = session("session-1", "user-1", "alice");
        session.setStartTimestamp(LocalDateTime.now().minusHours(9));
        manager.create("session-1", session);

        assertThat(manager.get("session-1")).isNull();
    }

    @Test
    void refreshRejectsAnIdleExpiredSession() {
        JdbcTemplate jdbcTemplate = emptyHistoryJdbcTemplate();
        SessionManagerImpl manager = new SessionManagerImpl(
                0, jdbcTemplate, null, 60);
        Session session = session("session-1", "user-1", "alice");
        session.setLastAccessTime(LocalDateTime.now().minusHours(2));
        manager.create("session-1", session);

        assertThat(manager.refresh("session-1")).isNull();
        assertThat(manager.get("session-1")).isNull();
    }

    @Test
    void redisPersistenceUsesTheSharedUserIndexForTheConcurrencyLimit() {
        JdbcTemplate jdbcTemplate = emptyHistoryJdbcTemplate();
        RedisConnectionFactory connectionFactory = mock(RedisConnectionFactory.class);
        RedisConnection connection = mock(RedisConnection.class);
        Jedis jedis = mock(Jedis.class);
        when(connectionFactory.getConnection()).thenReturn(connection);
        when(connectionFactory.open()).thenReturn(jedis);
        Session existing = session("session-1", "user-1", "alice");
        existing.setStartTimestamp(LocalDateTime.now().minusMinutes(10));
        when(jedis.zrange("brainid:session:user:user-1", 0, -1))
                .thenReturn(List.of("session-1"));
        when(jedis.get("brainid:session:session-1"))
                .thenReturn(ObjectTransformer.serialize(existing));
        when(connection.getObject("brainid:session:session-1")).thenReturn(existing);
        SessionManagerImpl manager = new SessionManagerImpl(
                2, jdbcTemplate, connectionFactory, 60, policyProvider(1));
        Session newest = session("session-2", "user-1", "alice");

        manager.create("session-2", newest);

        verify(jedis).zadd(eq("brainid:session:user:user-1"), anyDouble(), eq("session-2"));
        verify(jedis).zrem("brainid:session:user:user-1", "session-1");
        verify(jdbcTemplate).update(
                contains("update brainid_history_login set logouttime"),
                any(Object[].class),
                any(int[].class));
    }

    private SessionPolicyProvider policyProvider(int maxConcurrent) {
        SessionPolicyStore store = mock(SessionPolicyStore.class);
        when(store.findActive("inst-1")).thenReturn(Optional.of(new SessionPolicyRecord(
                "policy-1", "inst-1", maxConcurrent, 1800, 28800, 1, "admin",
                Instant.EPOCH, null, null)));
        return new SessionPolicyProvider(store, 5, 1800, 28800);
    }
}