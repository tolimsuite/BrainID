package cn.tolim.brainid.communal.data.authz.access;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.authorization.EffectiveRoleService;
import cn.tolim.brainid.communal.data.authorization.PolicyEngine;
import cn.tolim.brainid.communal.data.authorization.PolicyMatcher;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.sql.ResultSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ApplicationAccessServiceImplTest {

    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final EffectiveRoleService effectiveRoleService = mock(EffectiveRoleService.class);
    private final PolicyEngine policyEngine = mock(PolicyEngine.class);
    private final ApplicationAccessServiceImpl service =
            new ApplicationAccessServiceImpl(jdbcTemplate, effectiveRoleService, policyEngine, true);

    @Test
    void allowsAdministratorsWithoutGroupAccess() {
        stubApplication("app-1", "Portal", 1);
        stubSubject(1, null);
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
        stubSubject(1, null);
        stubGroupAccess(false);

        ApplicationAccessResult result =
                service.check("inst-1", "app-1", "user-1", false);

        assertThat(result.allowed()).isFalse();
    }

    @Test
    void allowsUsersInGroupWithApplicationAccess() {
        stubApplication("app-1", "Portal", 1);
        stubSubject(1, null);
        stubGroupAccess(true);

        ApplicationAccessResult result =
                service.check("inst-1", "app-1", "user-1", false);

        assertThat(result.allowed()).isTrue();
    }

    @Test
    void deniesDisabledApplicationAndDisabledUser() {
        stubApplication("app-1", "Portal", 4);
        stubSubject(1, null);
        stubGroupAccess(true);

        assertThat(service.check("inst-1", "app-1", "user-1", true).allowed())
                .isFalse();

        stubApplication("app-1", "Portal", 1);
        stubSubject(9, null);

        assertThat(service.check("inst-1", "app-1", "user-1", true).allowed())
                .isFalse();
    }

    @Test
    void accessQueryConsidersUserAndProjectGrants() {
        stubApplication("app-1", "Portal", 1);
        stubSubject(1, null);
        stubGroupAccess(true);

        ApplicationAccessResult result =
                service.check("inst-1", "app-1", "user-1", false);

        assertThat(result.allowed()).isTrue();
        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate).queryForObject(sql.capture(), eq(Boolean.class),
                any(Object[].class));
        assertThat(sql.getValue())
                .contains("brainid_user_grants", "brainid_project_grants", "brainid_access");
    }

    @Test
    void allowsRolesGrantedByAnOrganizationPolicyRule() {
        stubApplication("app-1", "Portal", 1);
        stubSubject(1, "org-1");
        stubGroupAccess(false);
        when(effectiveRoleService.effectiveRoles("inst-1", "app-1", "user-1", "org-1"))
                .thenReturn(Set.of("role-1"));
        when(policyEngine.decideForOrg("inst-1", "org-1", "role-1", "app:app-1", "access",
                Map.of())).thenReturn(PolicyMatcher.Decision.ALLOW);
        when(policyEngine.decide("inst-1", "role-1", "app-1", "app:app-1", "access", Map.of()))
                .thenReturn(PolicyMatcher.Decision.UNDEFINED);

        ApplicationAccessResult result =
                service.check("inst-1", "app-1", "user-1", false);

        assertThat(result.allowed()).isTrue();
    }

    @Test
    void allowsRolesGrantedByAnApplicationPolicyRule() {
        stubApplication("app-1", "Portal", 1);
        stubSubject(1, null);
        stubGroupAccess(false);
        when(effectiveRoleService.effectiveRoles("inst-1", "app-1", "user-1", null))
                .thenReturn(Set.of("role-1"));
        when(policyEngine.decideForOrg("inst-1", null, "role-1", "app:app-1", "access", Map.of()))
                .thenReturn(PolicyMatcher.Decision.UNDEFINED);
        when(policyEngine.decide("inst-1", "role-1", "app-1", "app:app-1", "access", Map.of()))
                .thenReturn(PolicyMatcher.Decision.ALLOW);

        ApplicationAccessResult result =
                service.check("inst-1", "app-1", "user-1", false);

        assertThat(result.allowed()).isTrue();
    }

    @Test
    void deniesRolesWithoutAnyAccessPolicyRule() {
        stubApplication("app-1", "Portal", 1);
        stubSubject(1, "org-1");
        stubGroupAccess(false);
        when(effectiveRoleService.effectiveRoles("inst-1", "app-1", "user-1", "org-1"))
                .thenReturn(Set.of("role-1"));
        when(policyEngine.decideForOrg("inst-1", "org-1", "role-1", "app:app-1", "access",
                Map.of())).thenReturn(PolicyMatcher.Decision.UNDEFINED);
        when(policyEngine.decide("inst-1", "role-1", "app-1", "app:app-1", "access", Map.of()))
                .thenReturn(PolicyMatcher.Decision.UNDEFINED);

        ApplicationAccessResult result =
                service.check("inst-1", "app-1", "user-1", false);

        assertThat(result.allowed()).isFalse();
    }

    @Test
    void deniesWhenTheOrganizationDomainDeniesAndTheApplicationDomainAllows() {
        stubApplication("app-1", "Portal", 1);
        stubSubject(1, "org-1");
        stubGroupAccess(false);
        when(effectiveRoleService.effectiveRoles("inst-1", "app-1", "user-1", "org-1"))
                .thenReturn(Set.of("role-1"));
        when(policyEngine.decideForOrg("inst-1", "org-1", "role-1", "app:app-1", "access",
                Map.of())).thenReturn(PolicyMatcher.Decision.DENY);
        when(policyEngine.decide("inst-1", "role-1", "app-1", "app:app-1", "access", Map.of()))
                .thenReturn(PolicyMatcher.Decision.ALLOW);

        ApplicationAccessResult result =
                service.check("inst-1", "app-1", "user-1", false);

        assertThat(result.allowed()).isFalse();
        verify(policyEngine, never()).decide(
                eq("inst-1"), eq("role-1"), eq("app-1"), eq("app:app-1"), eq("access"), any());
    }

    @Test
    void deniesWhenTheApplicationDomainDeniesAndTheOrganizationDomainAllows() {
        stubApplication("app-1", "Portal", 1);
        stubSubject(1, "org-1");
        stubGroupAccess(false);
        when(effectiveRoleService.effectiveRoles("inst-1", "app-1", "user-1", "org-1"))
                .thenReturn(Set.of("role-1"));
        when(policyEngine.decideForOrg("inst-1", "org-1", "role-1", "app:app-1", "access",
                Map.of())).thenReturn(PolicyMatcher.Decision.ALLOW);
        when(policyEngine.decide("inst-1", "role-1", "app-1", "app:app-1", "access", Map.of()))
                .thenReturn(PolicyMatcher.Decision.DENY);

        ApplicationAccessResult result =
                service.check("inst-1", "app-1", "user-1", false);

        assertThat(result.allowed()).isFalse();
    }

    @Test
    void deniesWhenOneRoleIsDeniedAndAnotherRoleIsAllowed() {
        stubApplication("app-1", "Portal", 1);
        stubSubject(1, "org-1");
        stubGroupAccess(false);
        when(effectiveRoleService.effectiveRoles("inst-1", "app-1", "user-1", "org-1"))
                .thenReturn(Set.of("role-allowed", "role-denied"));
        when(policyEngine.decideForOrg("inst-1", "org-1", "role-allowed", "app:app-1", "access",
                Map.of())).thenReturn(PolicyMatcher.Decision.ALLOW);
        when(policyEngine.decide("inst-1", "role-allowed", "app-1", "app:app-1", "access",
                Map.of())).thenReturn(PolicyMatcher.Decision.UNDEFINED);
        when(policyEngine.decideForOrg("inst-1", "org-1", "role-denied", "app:app-1", "access",
                Map.of())).thenReturn(PolicyMatcher.Decision.DENY);
        when(policyEngine.decide("inst-1", "role-denied", "app-1", "app:app-1", "access",
                Map.of())).thenReturn(PolicyMatcher.Decision.UNDEFINED);

        ApplicationAccessResult result =
                service.check("inst-1", "app-1", "user-1", false);

        assertThat(result.allowed()).isFalse();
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

    private void stubSubject(int status, String orgId) {
        when(jdbcTemplate.query(
                contains("from brainid_userinfo"),
                any(RowMapper.class),
                any(Object[].class)))
                .thenAnswer(invocation -> {
                    RowMapper<?> mapper = invocation.getArgument(1);
                    ResultSet resultSet = mock(ResultSet.class);
                    when(resultSet.getInt("status")).thenReturn(status);
                    when(resultSet.getString("orgid")).thenReturn(orgId);
                    return List.of(mapper.mapRow(resultSet, 0));
                });
    }

    private void stubGroupAccess(boolean granted) {
        when(jdbcTemplate.queryForObject(
                anyString(),
                eq(Boolean.class),
                any(Object[].class)))
                .thenReturn(granted);
    }
}
