package cn.tolim.brainid.communal.authentication.core.session.impl;

import cn.tolim.brainid.communal.authentication.core.session.Session;
import cn.tolim.brainid.communal.data.history.entity.HistoryLogin;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnection;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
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
        verify(connection).close();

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
