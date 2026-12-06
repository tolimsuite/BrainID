package cn.tolim.brainid.communal.data.governance;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EffectiveRoleQueryTest {

    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final EffectiveRoleQuery query = new EffectiveRoleQuery(jdbcTemplate);

    @Test
    void holdersMergeEffectiveRolesPerUser() {
        when(jdbcTemplate.query(anyString(), any(RowMapper.class),
                any(), any(), any(), any(), any()))
                .thenAnswer(invocation -> {
                    RowMapper<?> mapper = invocation.getArgument(1);
                    return List.of(
                            mapper.mapRow(row("user-1", "sara", "Sara", "role-a"), 0),
                            mapper.mapRow(row("user-1", "sara", "Sara", "role-b"), 1),
                            mapper.mapRow(row("user-2", "bob", "Bob", "role-a"), 2));
                });

        List<EffectiveRoleHolder> holders = query.holders("inst-1");

        assertThat(holders).containsExactly(
                new EffectiveRoleHolder("user-1", "sara", "Sara", Set.of("role-a", "role-b")),
                new EffectiveRoleHolder("user-2", "bob", "Bob", Set.of("role-a")));
    }

    @Test
    void scopedHoldersBindTheTenantApplicationAndRoleFilter() {
        when(jdbcTemplate.query(anyString(), any(RowMapper.class),
                any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(List.of());

        query.holders("inst-1", "app-1", List.of("role-a", "role-b"));

        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object> first = ArgumentCaptor.forClass(Object.class);
        ArgumentCaptor<Object> second = ArgumentCaptor.forClass(Object.class);
        ArgumentCaptor<Object> third = ArgumentCaptor.forClass(Object.class);
        ArgumentCaptor<Object> fourth = ArgumentCaptor.forClass(Object.class);
        ArgumentCaptor<Object> fifth = ArgumentCaptor.forClass(Object.class);
        ArgumentCaptor<Object> appId = ArgumentCaptor.forClass(Object.class);
        ArgumentCaptor<Object> roleA = ArgumentCaptor.forClass(Object.class);
        ArgumentCaptor<Object> roleB = ArgumentCaptor.forClass(Object.class);
        verify(jdbcTemplate).query(sql.capture(), any(RowMapper.class), first.capture(),
                second.capture(), third.capture(), fourth.capture(), fifth.capture(),
                appId.capture(), roleA.capture(), roleB.capture());

        assertThat(sql.getValue()).contains("scope.appid = ?")
                .contains("scope.id in (?, ?)");
        assertThat(List.of(first.getValue(), second.getValue(), third.getValue(),
                fourth.getValue(), fifth.getValue()))
                .containsOnly("inst-1");
        assertThat(appId.getValue()).isEqualTo("app-1");
        assertThat(roleA.getValue()).isEqualTo("role-a");
        assertThat(roleB.getValue()).isEqualTo("role-b");
    }

    @Test
    void grantSourcesMapGroupAndRoleRowsInOrder() {
        when(jdbcTemplate.query(anyString(), any(RowMapper.class),
                any(), any(), any(), any(), any(), any(), any()))
                .thenAnswer(invocation -> {
                    RowMapper<?> mapper = invocation.getArgument(1);
                    return List.of(
                            mapper.mapRow(sourceRow("GROUP", "group-1", "Payments Team"), 0),
                            mapper.mapRow(sourceRow("ROLE", "role-descendant", "Payments Clerk"),
                                    1));
                });

        List<RoleGrantSource> sources = query.grantSources("inst-1", "user-1", "role-a");

        assertThat(sources).containsExactly(
                new RoleGrantSource(RoleGrantSource.GrantSourceType.GROUP, "group-1",
                        "Payments Team"),
                new RoleGrantSource(RoleGrantSource.GrantSourceType.ROLE, "role-descendant",
                        "Payments Clerk"));
    }

    @Test
    void removeDirectMemberTargetsOnlyUserGrantRows() {
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);

        assertThat(query.removeDirectMember("inst-1", "user-1", "role-a")).isTrue();

        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object> instId = ArgumentCaptor.forClass(Object.class);
        ArgumentCaptor<Object> userId = ArgumentCaptor.forClass(Object.class);
        ArgumentCaptor<Object> roleId = ArgumentCaptor.forClass(Object.class);
        verify(jdbcTemplate).update(sql.capture(), instId.capture(), userId.capture(),
                roleId.capture());
        assertThat(sql.getValue()).contains("type in ('USER', 'USER-DYNAMIC')");
        assertThat(instId.getValue()).isEqualTo("inst-1");
        assertThat(userId.getValue()).isEqualTo("user-1");
        assertThat(roleId.getValue()).isEqualTo("role-a");
    }

    private static ResultSet row(String userId, String username, String displayName,
                                 String roleId) throws SQLException {
        ResultSet row = mock(ResultSet.class);
        when(row.getString("userid")).thenReturn(userId);
        when(row.getString("username")).thenReturn(username);
        when(row.getString("displayname")).thenReturn(displayName);
        when(row.getString("roleid")).thenReturn(roleId);
        return row;
    }

    private static ResultSet sourceRow(String kind, String sourceId, String sourceName)
            throws SQLException {
        ResultSet row = mock(ResultSet.class);
        when(row.getString("kind")).thenReturn(kind);
        when(row.getString("sourceid")).thenReturn(sourceId);
        when(row.getString("sourcename")).thenReturn(sourceName);
        return row;
    }
}