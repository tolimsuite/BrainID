package cn.tolim.brainid.mgpt.authorization;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.authorization.PolicyEngine;
import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.context.request.RequestContextHolder;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ConsoleScopeGuardTest {

    private PolicyEngine policyEngine;
    private ConsoleScopeGuard guard;
    private UserInfo administrator;

    @BeforeEach
    void setUp() {
        RequestContextHolder.resetRequestAttributes();
        policyEngine = mock(PolicyEngine.class);
        guard = new ConsoleScopeGuard(policyEngine);
        administrator = user("admin-1");
        administrator.setOrgId("org-9");
    }

    @Test
    void orgAdminCanAccessUsersInScope() {
        when(policyEngine.orgAdminScopes("inst-1", "admin-1")).thenReturn(Set.of("org-1"));

        assertThat(guard.canAccessUser(administrator, user("user-1", "org-1"))).isTrue();
    }

    @Test
    void orgAdminCannotAccessUsersOutsideScope() {
        when(policyEngine.orgAdminScopes("inst-1", "admin-1")).thenReturn(Set.of("org-1"));

        assertThat(guard.canAccessUser(administrator, user("user-2", "org-2"))).isFalse();
        assertThatThrownBy(() -> guard.requireUserScope(administrator, user("user-2", "org-2")))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("User was not found");
    }

    @Test
    void instanceAdminIsUnrestricted() {
        when(policyEngine.isInstanceAdmin("inst-1", "admin-1")).thenReturn(true);

        assertThat(guard.canAccessUser(administrator, user("user-2", "org-2"))).isTrue();
        assertThat(guard.canAccessApplication(administrator, application("app-1", "org-2")))
                .isTrue();
    }

    @Test
    void projectScopeGrantsAccessToAnExplicitApplication() {
        when(policyEngine.projectAdminScopes("inst-1", "admin-1")).thenReturn(Set.of("app-1"));

        assertThat(guard.canAccessApplication(administrator, application("app-1", "org-2")))
                .isTrue();
        assertThat(guard.canAccessApplication(administrator, application("app-2", "org-2")))
                .isFalse();
    }

    @Test
    void applicationScopeMatrixCoversEveryAdministrationRole() {
        when(policyEngine.orgAdminScopes("inst-1", "admin-1")).thenReturn(Set.of("org-1"));
        when(policyEngine.projectAdminScopes("inst-1", "admin-1")).thenReturn(Set.of("app-3"));

        assertThat(guard.canAccessApplication(administrator, application("app-1", "org-1")))
                .isTrue();
        assertThat(guard.canAccessApplication(administrator, application("app-9", "org-9")))
                .isTrue();
        assertThat(guard.canAccessApplication(administrator, application("app-2", "org-2")))
                .isFalse();
        assertThat(guard.canAccessApplication(administrator, application("app-3", "org-2")))
                .isTrue();
        assertThat(guard.canAccessApplication(administrator, application("app-4", null)))
                .isFalse();

        when(policyEngine.isInstanceAdmin("inst-1", "admin-1")).thenReturn(true);

        assertThat(guard.canAccessApplication(administrator, application("app-2", "org-2")))
                .isTrue();
        assertThat(guard.canAccessApplication(administrator, application("app-4", null)))
                .isTrue();
    }

    @Test
    void instanceAdministratorCanManageEveryGroup() {
        when(policyEngine.isInstanceAdmin("inst-1", "admin-1")).thenReturn(true);

        assertThat(guard.canAccessGroup(administrator, group("group-1", null))).isTrue();
        assertThat(guard.canAccessGroup(administrator, group("group-2", "org-2"))).isTrue();
    }

    @Test
    void groupScopeRequiresEveryGroupOrganizationToBeInScope() {
        when(policyEngine.orgAdminScopes("inst-1", "admin-1")).thenReturn(Set.of("org-1"));

        assertThat(guard.canAccessGroup(administrator, group("group-1", "org-1,org-9")))
                .isTrue();
        assertThat(guard.canAccessGroup(administrator, group("group-2", "org-1,org-2")))
                .isFalse();
        assertThat(guard.canAccessGroup(administrator, group("group-3", "org-2"))).isFalse();
    }

    @Test
    void groupScopeRejectsTenantWideGroupsOutsideInstanceAdministration() {
        when(policyEngine.orgAdminScopes("inst-1", "admin-1")).thenReturn(Set.of("org-1"));

        assertThat(guard.canAccessGroup(administrator, group("group-1", null))).isFalse();
        assertThat(guard.canAccessGroup(administrator, group("group-2", " "))).isFalse();
        assertThatThrownBy(() -> guard.requireGroupScope(administrator, group("group-1", null)))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Group was not found");
    }

    @Test
    void applicationInTheAdministratorOrganizationIsAccessible() {
        when(policyEngine.projectAdminScopes("inst-1", "admin-1")).thenReturn(Set.of());

        assertThat(guard.canAccessApplication(administrator, application("app-1", "org-9")))
                .isTrue();
        assertThat(guard.canAccessApplication(administrator, application("app-2", null)))
                .isFalse();
    }

    @Test
    void organizationScopeGuardRejectsOrganizationsOutsideScope() {
        when(policyEngine.orgAdminScopes("inst-1", "admin-1")).thenReturn(Set.of("org-1"));

        assertThatThrownBy(() -> guard.requireOrganizationScope(administrator, "org-2"))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Organization was not found");
    }

    @Test
    void orgAdminCanAccessApplicationsOwnedByTheAdministratorOrganizations() {
        when(policyEngine.orgAdminScopes("inst-1", "admin-1")).thenReturn(Set.of("org-1"));
        when(policyEngine.projectAdminScopes("inst-1", "admin-1")).thenReturn(Set.of());

        assertThat(guard.canAccessApplication(administrator, application("app-1", "org-1")))
                .isTrue();
        assertThat(guard.canAccessApplication(administrator, application("app-2", "org-2")))
                .isFalse();
    }

    private static UserInfo user(String id) {
        UserInfo user = new UserInfo();
        user.setId(id);
        user.setInstId("inst-1");
        return user;
    }

    private static UserInfo user(String id, String orgId) {
        UserInfo user = user(id);
        user.setOrgId(orgId);
        return user;
    }

    private static Apps application(String id, String orgId) {
        Apps application = new Apps();
        application.setId(id);
        application.setInstId("inst-1");
        application.setOrgId(orgId);
        return application;
    }

    private static Groups group(String id, String orgIdsList) {
        Groups group = new Groups();
        group.setId(id);
        group.setInstId("inst-1");
        group.setOrgIdsList(orgIdsList);
        return group;
    }
}
