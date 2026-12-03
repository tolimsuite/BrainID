package cn.tolim.brainid.mgpt.schedule;

import cn.tolim.brainid.communal.authentication.core.session.SessionCategory;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.data.history.entity.HistoryLogin;
import cn.tolim.brainid.communal.data.idm.service.GroupsService;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import cn.tolim.brainid.communal.data.permissions.service.RolesService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ManagementScheduledJobsTest {

    @Test
    void terminatesMissingManagementSessionsAndRunsMaintenanceJobs() {
        SessionManager sessions = mock(SessionManager.class);
        OrganizationsService organizations = mock(OrganizationsService.class);
        GroupsService groups = mock(GroupsService.class);
        RolesService roles = mock(RolesService.class);
        HistoryLogin login = new HistoryLogin();
        login.setSessionId("expired-session");
        login.setUserId("user-1");
        login.setUsername("alice");
        when(sessions.querySessions(SessionCategory.MGMT)).thenReturn(List.of(login));

        ManagementScheduledJobs jobs = new ManagementScheduledJobs(
                sessions, organizations, groups, roles,
                mock(cn.tolim.brainid.communal.data.organization.service.InstitutionsService.class),
                mock(cn.tolim.brainid.communal.data.authz.decision.AuthorizationVersionService.class),
                mock(cn.tolim.brainid.communal.data.apps.service.AppsService.class),
                mock(cn.tolim.brainid.mgpt.application.manifest.ApplicationManifestSyncService.class));
        jobs.cleanExpiredManagementSessions();
        jobs.rebuildOrganizationPaths();
        jobs.refreshDynamicGroups();
        jobs.refreshDynamicRoles();

        verify(sessions).terminate("expired-session", "user-1", "alice");
        verify(organizations).reorgNamePath(null);
        verify(groups).refreshAllDynamicGroups();
        verify(roles).refreshAllDynamicRoles();
    }
}
