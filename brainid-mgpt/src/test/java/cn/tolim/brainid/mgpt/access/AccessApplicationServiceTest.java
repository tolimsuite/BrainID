package cn.tolim.brainid.mgpt.access;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.access.entity.Access;
import cn.tolim.brainid.communal.data.access.mapper.AccessMapper;
import cn.tolim.brainid.communal.data.access.service.AccessService;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.GroupsService;
import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;
import cn.tolim.brainid.mgpt.authorization.ConsoleScopeGuard;
import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.mgpt.support.PageResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AccessApplicationServiceTest {

    private AccessService accessService;
    private AccessMapper accessMapper;
    private GroupsService groupsService;
    private AppsService appsService;
    private ConsoleScopeGuard scopeGuard;
    private AccessApplicationService service;
    private UserInfo currentUser;
    private Apps portal;
    private Groups administrators;

    @BeforeEach
    void setUp() {
        accessService = mock(AccessService.class);
        accessMapper = mock(AccessMapper.class);
        appsService = mock(AppsService.class);
        groupsService = mock(GroupsService.class);
        scopeGuard = mock(ConsoleScopeGuard.class);
        service = new AccessApplicationService(
                accessService,
                accessMapper,
                appsService,
                groupsService,
                mock(HistorySystemLogsService.class),
                new AdminDtoMapper(JsonMapper.builder()
                        .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                        .build()),
                scopeGuard);
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
        when(scopeGuard.isInstanceAdmin(currentUser)).thenReturn(true);
        portal = application("app-1", "Portal");
        when(appsService.get("app-1")).thenReturn(portal);
        administrators = group("group-1", "Administrators");
        when(groupsService.get("group-1", "inst-1")).thenReturn(administrators);
        when(accessService.insert(any(Access.class))).thenReturn(true);
        when(accessMapper.deleteAccess(any(), any())).thenReturn(1);
    }

    @Test
    void addCreatesGroupApplicationAccess() {
        service.add(new AccessViews.AccessRequest("group-1", "app-1"), currentUser);

        ArgumentCaptor<Access> captor = ArgumentCaptor.forClass(Access.class);
        verify(accessService).insert(captor.capture());
        Access access = captor.getValue();
        assertThat(access.getGroupId()).isEqualTo("group-1");
        assertThat(access.getGroupName()).isEqualTo("Administrators");
        assertThat(access.getAppId()).isEqualTo("app-1");
        assertThat(access.getAppName()).isEqualTo("Portal");
        assertThat(access.getInstId()).isEqualTo("inst-1");
    }

    @Test
    void addRejectsUnknownGroup() {
        when(groupsService.get("missing", "inst-1")).thenReturn(null);

        assertThatThrownBy(() ->
                service.add(new AccessViews.AccessRequest("missing", "app-1"), currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("missing");
    }

    @Test
    void addRejectsCrossTenantApplication() {
        Apps foreign = application("app-2", "Foreign");
        foreign.setInstId("inst-2");
        when(appsService.get("app-2")).thenReturn(foreign);

        assertThatThrownBy(() ->
                service.add(new AccessViews.AccessRequest("group-1", "app-2"), currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("app-2");
    }

    @Test
    void addRequiresGroupAndApplication() {
        assertThatThrownBy(() ->
                service.add(new AccessViews.AccessRequest(" ", "app-1"), currentUser))
                .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() ->
                service.add(new AccessViews.AccessRequest("group-1", " "), currentUser))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    void addEnforcesTheApplicationScopeOfTheTargetApplication() {
        when(scopeGuard.isInstanceAdmin(currentUser)).thenReturn(false);

        service.add(new AccessViews.AccessRequest("group-1", "app-1"), currentUser);

        verify(scopeGuard).requireApplicationScope(currentUser, portal);
        verify(scopeGuard).requireGroupScope(currentUser, administrators);
        verify(accessService).insert(any(Access.class));
    }

    @Test
    void addRejectsAnApplicationOutsideTheOrganizationScope() {
        when(scopeGuard.isInstanceAdmin(currentUser)).thenReturn(false);
        doThrow(new NotFoundException("APPLICATION_NOT_FOUND",
                "Application was not found: app-1"))
                .when(scopeGuard).requireApplicationScope(currentUser, portal);

        assertThatThrownBy(() ->
                service.add(new AccessViews.AccessRequest("group-1", "app-1"), currentUser))
                .isInstanceOfSatisfying(NotFoundException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("APPLICATION_NOT_FOUND"));
        verify(accessService, never()).insert(any(Access.class));
    }

    @Test
    void addRejectsAGroupOutsideTheOrganizationScope() {
        when(scopeGuard.isInstanceAdmin(currentUser)).thenReturn(false);
        doThrow(new NotFoundException("GROUP_NOT_FOUND", "Group was not found: group-1"))
                .when(scopeGuard).requireGroupScope(currentUser, administrators);

        assertThatThrownBy(() ->
                service.add(new AccessViews.AccessRequest("group-1", "app-1"), currentUser))
                .isInstanceOfSatisfying(NotFoundException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("GROUP_NOT_FOUND"));
        verify(accessService, never()).insert(any(Access.class));
    }

    @Test
    void deleteRemovesOwnedEntries() {
        Access access = access("access-1", "group-1", "app-1");
        when(accessService.get("access-1")).thenReturn(access);

        service.delete(List.of("access-1"), currentUser);

        verify(accessMapper).deleteAccess("access-1", "inst-1");
    }

    @Test
    void deleteRejectsCrossTenantEntry() {
        Access access = new Access();
        access.setId("access-1");
        access.setInstId("inst-2");
        when(accessService.get("access-1")).thenReturn(access);

        assertThatThrownBy(() -> service.delete(List.of("access-1"), currentUser))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void deleteRejectsAnEntryOutsideTheOrganizationScope() {
        Access access = access("access-1", "group-1", "app-1");
        when(accessService.get("access-1")).thenReturn(access);
        when(scopeGuard.isInstanceAdmin(currentUser)).thenReturn(false);
        doThrow(new NotFoundException("APPLICATION_NOT_FOUND",
                "Application was not found: app-1"))
                .when(scopeGuard).requireApplicationScope(currentUser, portal);

        assertThatThrownBy(() -> service.delete(List.of("access-1"), currentUser))
                .isInstanceOfSatisfying(NotFoundException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("APPLICATION_NOT_FOUND"));
        verify(accessMapper, never()).deleteAccess(any(), any());
    }

    @Test
    void pageFiltersRowsOutsideTheOrganizationScope() {
        Access allowed = access("access-1", "group-1", "app-1");
        Access denied = access("access-2", "group-1", "app-2");
        when(accessService.fetchPageResults(eq("appsInGroup"), any(Access.class)))
                .thenReturn(new JpaPageResults<>(1, 20, 2L, List.of(allowed, denied)));
        Apps other = application("app-2", "Other");
        when(appsService.get("app-2")).thenReturn(other);
        when(scopeGuard.isInstanceAdmin(currentUser)).thenReturn(false);
        when(scopeGuard.canAccessApplication(currentUser, portal)).thenReturn(true);
        when(scopeGuard.canAccessApplication(currentUser, other)).thenReturn(false);
        when(scopeGuard.canAccessGroup(currentUser, administrators)).thenReturn(true);

        PageResult<AccessViews.AccessView> result = service.appsInGroup(query(), currentUser);

        assertThat(result.rows()).extracting(AccessViews.AccessView::appId)
                .containsExactly("app-1");
        assertThat(result.records()).isEqualTo(2L);
    }

    @Test
    void pageFiltersRowsForGroupsOutsideTheOrganizationScope() {
        Access row = access("access-1", "group-1", "app-1");
        when(accessService.fetchPageResults(eq("appsInGroup"), any(Access.class)))
                .thenReturn(new JpaPageResults<>(1, 20, 1L, List.of(row)));
        when(scopeGuard.isInstanceAdmin(currentUser)).thenReturn(false);
        when(scopeGuard.canAccessApplication(currentUser, portal)).thenReturn(true);
        when(scopeGuard.canAccessGroup(currentUser, administrators)).thenReturn(false);

        PageResult<AccessViews.AccessView> result = service.appsInGroup(query(), currentUser);

        assertThat(result.rows()).isEmpty();
    }

    @Test
    void pageRejectsAnExplicitFilterOutsideTheOrganizationScope() {
        Apps other = application("app-2", "Other");
        when(appsService.get("app-2")).thenReturn(other);
        when(scopeGuard.isInstanceAdmin(currentUser)).thenReturn(false);
        doThrow(new NotFoundException("APPLICATION_NOT_FOUND",
                "Application was not found: app-2"))
                .when(scopeGuard).requireApplicationScope(currentUser, other);

        AccessViews.AccessQuery query = new AccessViews.AccessQuery(
                null, null, null, "app-2", null, 1, 20, null, null, null, null);

        assertThatThrownBy(() -> service.appsInGroup(query, currentUser))
                .isInstanceOfSatisfying(NotFoundException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("APPLICATION_NOT_FOUND"));
    }

    private static AccessViews.AccessQuery query() {
        return new AccessViews.AccessQuery(null, null, null, null, null, 1, 20,
                null, null, null, null);
    }

    private static Access access(String id, String groupId, String appId) {
        Access access = new Access();
        access.setId(id);
        access.setGroupId(groupId);
        access.setAppId(appId);
        access.setInstId("inst-1");
        return access;
    }

    private static Apps application(String id, String name) {
        Apps application = new Apps();
        application.setId(id);
        application.setAppName(name);
        application.setInstId("inst-1");
        return application;
    }

    private static Groups group(String id, String name) {
        Groups group = new Groups();
        group.setId(id);
        group.setGroupName(name);
        group.setInstId("inst-1");
        return group;
    }
}
