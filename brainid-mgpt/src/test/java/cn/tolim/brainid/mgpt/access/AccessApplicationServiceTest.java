package cn.tolim.brainid.mgpt.access;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.access.entity.Access;
import cn.tolim.brainid.communal.data.access.mapper.AccessMapper;
import cn.tolim.brainid.communal.data.access.service.AccessService;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationVersionService;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.GroupsService;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AccessApplicationServiceTest {

    private AccessService accessService;
    private AccessMapper accessMapper;
    private OrganizationsService organizationsService;
    private AuthorizationVersionService versionService;
    private AccessApplicationService service;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        accessService = mock(AccessService.class);
        accessMapper = mock(AccessMapper.class);
        AppsService appsService = mock(AppsService.class);
        GroupsService groupsService = mock(GroupsService.class);
        organizationsService = mock(OrganizationsService.class);
        versionService = mock(AuthorizationVersionService.class);
        service = new AccessApplicationService(
                accessService,
                accessMapper,
                appsService,
                groupsService,
                mock(UserInfoService.class),
                organizationsService,
                versionService,
                mock(HistorySystemLogsService.class),
                new AdminDtoMapper(JsonMapper.builder()
                        .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                        .build()));
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setInstId("inst-1");
        Apps application = new Apps();
        application.setId("app-1");
        application.setAppName("Portal");
        application.setInstId("inst-1");
        when(appsService.get("app-1")).thenReturn(application);
        Groups group = new Groups();
        group.setId("group-1");
        group.setGroupName("Administrators");
        when(groupsService.get("group-1", "inst-1")).thenReturn(group);
        when(accessService.insert(any(Access.class))).thenReturn(true);
        when(accessMapper.deleteAccess(any(), any())).thenReturn(1);
        Organizations organization = new Organizations();
        organization.setId("org-1");
        organization.setOrgName("Sales");
        when(organizationsService.get("org-1", "inst-1")).thenReturn(organization);
    }

    @Test
    void legacyRequestDefaultsToGroupSubjectAndBumpsApplicationVersion() {
        service.add(new AccessViews.AccessRequest("group-1", "app-1"), currentUser);

        ArgumentCaptor<Access> captor = ArgumentCaptor.forClass(Access.class);
        verify(accessService).insert(captor.capture());
        Access access = captor.getValue();
        assertThat(access.getSubjectType()).isEqualTo("GROUP");
        assertThat(access.getSubjectId()).isEqualTo("group-1");
        assertThat(access.getGroupId()).isEqualTo("group-1");
        assertThat(access.getIncludeDescendants()).isZero();
        verify(versionService).bumpApp("inst-1", "app-1");
    }

    @Test
    void allSubjectUsesWildcardWithoutLegacyGroup() {
        service.add(new AccessViews.AccessRequest(
                null, "app-1", "ALL", "*", null), currentUser);

        ArgumentCaptor<Access> captor = ArgumentCaptor.forClass(Access.class);
        verify(accessService).insert(captor.capture());
        assertThat(captor.getValue().getSubjectType()).isEqualTo("ALL");
        assertThat(captor.getValue().getSubjectId()).isEqualTo("*");
        assertThat(captor.getValue().getGroupId()).isNull();
    }

    @Test
    void organizationSubjectPersistsDescendantFlag() {
        service.add(new AccessViews.AccessRequest(
                null, "app-1", "ORG", "org-1", true), currentUser);

        ArgumentCaptor<Access> captor = ArgumentCaptor.forClass(Access.class);
        verify(accessService).insert(captor.capture());
        assertThat(captor.getValue().getSubjectType()).isEqualTo("ORG");
        assertThat(captor.getValue().getSubjectId()).isEqualTo("org-1");
        assertThat(captor.getValue().getIncludeDescendants()).isEqualTo(1);
    }

    @Test
    void deleteSoftDeletesAndBumpsApplicationVersion() {
        Access access = new Access();
        access.setId("access-1");
        access.setAppId("app-1");
        access.setInstId("inst-1");
        when(accessService.get("access-1")).thenReturn(access);

        service.delete(List.of("access-1"), currentUser);

        verify(accessMapper).deleteAccess("access-1", "inst-1");
        verify(accessService, never()).deleteBatch(any());
        verify(versionService).bumpApp("inst-1", "app-1");
    }

    @Test
    void deletedSubjectCanBeAddedAgainAfterSoftDelete() {
        Access access = new Access();
        access.setId("access-1");
        access.setAppId("app-1");
        access.setInstId("inst-1");
        when(accessService.get("access-1")).thenReturn(access);

        service.delete(List.of("access-1"), currentUser);
        service.add(new AccessViews.AccessRequest("group-1", "app-1"), currentUser);

        verify(accessMapper).deleteAccess("access-1", "inst-1");
        verify(accessService).insert(any(Access.class));
    }

    @Test
    void queryMapsOrganizationSubjectAndCurrentTenant() {
        when(accessService.fetchPageResults(eq("appsInGroup"), any(Access.class)))
                .thenReturn(new JpaPageResults<>(1, 20, 0L, List.of()));

        service.appsInGroup(new AccessViews.AccessQuery(
                null, null, null, "app-1", null,
                1, 20, null, null, null, null,
                "ORG", "org-1", true), currentUser);

        ArgumentCaptor<Access> captor = ArgumentCaptor.forClass(Access.class);
        verify(accessService).fetchPageResults(eq("appsInGroup"), captor.capture());
        Access filter = captor.getValue();
        assertThat(filter.getInstId()).isEqualTo("inst-1");
        assertThat(filter.getSubjectType()).isEqualTo("ORG");
        assertThat(filter.getSubjectId()).isEqualTo("org-1");
        assertThat(filter.getIncludeDescendants()).isEqualTo(1);
        assertThat(filter.getGroupId()).isNull();
    }

    @Test
    void queryKeepsLegacyGroupIdCompatibility() {
        when(accessService.fetchPageResults(eq("appsNotInGroup"), any(Access.class)))
                .thenReturn(new JpaPageResults<>(1, 20, 0L, List.of()));

        service.appsNotInGroup(new AccessViews.AccessQuery(
                null, "group-1", null, null, null,
                1, 20, null, null, null, null,
                null, null, null), currentUser);

        ArgumentCaptor<Access> captor = ArgumentCaptor.forClass(Access.class);
        verify(accessService).fetchPageResults(eq("appsNotInGroup"), captor.capture());
        Access filter = captor.getValue();
        assertThat(filter.getSubjectType()).isEqualTo("GROUP");
        assertThat(filter.getSubjectId()).isEqualTo("group-1");
        assertThat(filter.getGroupId()).isEqualTo("group-1");
        assertThat(filter.getInstId()).isEqualTo("inst-1");
    }

    @Test
    void queryMapsAllAndUserSubjects() {
        when(accessService.fetchPageResults(eq("appsInGroup"), any(Access.class)))
                .thenReturn(new JpaPageResults<>(1, 20, 0L, List.of()));

        service.appsInGroup(new AccessViews.AccessQuery(
                null, null, null, null, null,
                1, 20, null, null, null, null,
                "ALL", null, null), currentUser);
        service.appsInGroup(new AccessViews.AccessQuery(
                null, null, null, null, null,
                1, 20, null, null, null, null,
                "USER", "user-1", false), currentUser);

        ArgumentCaptor<Access> captor = ArgumentCaptor.forClass(Access.class);
        verify(accessService, times(2))
                .fetchPageResults(eq("appsInGroup"), captor.capture());
        assertThat(captor.getAllValues().get(0).getSubjectType()).isEqualTo("ALL");
        assertThat(captor.getAllValues().get(0).getSubjectId()).isEqualTo("*");
        assertThat(captor.getAllValues().get(0).getGroupId()).isNull();
        assertThat(captor.getAllValues().get(1).getSubjectType()).isEqualTo("USER");
        assertThat(captor.getAllValues().get(1).getSubjectId()).isEqualTo("user-1");
        assertThat(captor.getAllValues().get(1).getGroupId()).isNull();
    }

    @Test
    void queryRejectsDescendantsForNonOrganizationSubject() {
        AccessViews.AccessQuery query = new AccessViews.AccessQuery(
                null, null, null, null, null,
                1, 20, null, null, null, null,
                "USER", "user-1", true);

        assertThatThrownBy(() -> service.appsInGroup(query, currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("includeDescendants");
        verify(accessService, never()).fetchPageResults(any(), any(Access.class));
    }
}
