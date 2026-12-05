package cn.tolim.brainid.communal.data.authz.access;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.sql.ResultSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ApplicationAccessServiceImplTest {

    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final ApplicationAccessServiceImpl service =
            new ApplicationAccessServiceImpl(jdbcTemplate, true);

    @Test
    void allowsAdministratorsWithoutGroupAccess() {
        stubApplication("app-1", "Portal", 1);
        stubUserStatus(1);
        stubGroupAccess(false);

        ApplicationAccessResult result =
                service.check("inst-1", "app-1", "user-1", true);

        assertThat(result.allowed()).isTrue();
        assertThat(result.appId()).isEqualTo("app-1");
        assertThat(result.appName()).isEqualTo("Portal");
    }

    @Test
    void deniesUsersWithoutGroupAccess() {
        stubApplication("app-1", "Portal", 1);
        stubUserStatus(1);
        stubGroupAccess(false);

        ApplicationAccessResult result =
                service.check("inst-1", "app-1", "user-1", false);

        assertThat(result.allowed()).isFalse();
    }

    @Test
    void allowsUsersInGroupWithApplicationAccess() {
        stubApplication("app-1", "Portal", 1);
        stubUserStatus(1);
        stubGroupAccess(true);

        ApplicationAccessResult result =
                service.check("inst-1", "app-1", "user-1", false);

        assertThat(result.allowed()).isTrue();
    }

    @Test
    void deniesDisabledApplicationAndDisabledUser() {
        stubApplication("app-1", "Portal", 4);
        stubUserStatus(1);
        stubGroupAccess(true);

        assertThat(service.check("inst-1", "app-1", "user-1", true).allowed())
                .isFalse();

        stubApplication("app-1", "Portal", 1);
        stubUserStatus(9);

        assertThat(service.check("inst-1", "app-1", "user-1", true).allowed())
                .isFalse();
    }

    @Test
    void rejectsUnknownApplication() {
        when(jdbcTemplate.query(
                contains("from brainid_apps"),
                any(RowMapper.class),
                any(Object[].class)))
                .thenReturn(List.of());

        assertThatThrownBy(() -> service.check("inst-1", "missing", "user-1", false))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("missing");
    }

    @Test
    void rejectsBlankIdentifiers() {
        assertThatThrownBy(() -> service.check(" ", "app-1", "user-1", false))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.check("inst-1", "", "user-1", false))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.check("inst-1", "app-1", null, false))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private void stubApplication(String id, String name, int status) {
        when(jdbcTemplate.query(
                contains("from brainid_apps"),
                any(RowMapper.class),
                any(Object[].class)))
                .thenAnswer(invocation -> {
                    RowMapper<?> mapper = invocation.getArgument(1);
                    ResultSet resultSet = mock(ResultSet.class);
                    when(resultSet.getString("id")).thenReturn(id);
                    when(resultSet.getString("appname")).thenReturn(name);
                    when(resultSet.getInt("status")).thenReturn(status);
                    return List.of(mapper.mapRow(resultSet, 0));
                });
    }

    private void stubUserStatus(int status) {
        when(jdbcTemplate.query(
                contains("from brainid_userinfo"),
                any(RowMapper.class),
                any(Object[].class)))
                .thenReturn(List.of(status));
    }

    private void stubGroupAccess(boolean granted) {
        when(jdbcTemplate.queryForObject(
                anyString(),
                eq(Boolean.class),
                any(Object[].class)))
                .thenReturn(granted);
    }
}