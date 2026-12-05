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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AccessApplicationServiceTest {

    private AccessService accessService;
    private AccessMapper accessMapper;
    private GroupsService groupsService;
    private AppsService appsService;
    private AccessApplicationService service;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        accessService = mock(AccessService.class);
        accessMapper = mock(AccessMapper.class);
        appsService = mock(AppsService.class);
        groupsService = mock(GroupsService.class);
        service = new AccessApplicationService(
                accessService,
                accessMapper,
                appsService,
                groupsService,
                mock(HistorySystemLogsService.class),
                new AdminDtoMapper(JsonMapper.builder()
                        .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                        .build()));
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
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
        Apps foreign = new Apps();
        foreign.setId("app-2");
        foreign.setAppName("Foreign");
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
    void deleteRemovesOwnedEntries() {
        Access access = new Access();
        access.setId("access-1");
        access.setAppId("app-1");
        access.setInstId("inst-1");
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
}