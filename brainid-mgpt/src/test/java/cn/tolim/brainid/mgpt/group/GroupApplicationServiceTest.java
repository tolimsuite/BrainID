package cn.tolim.brainid.mgpt.group;

import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.GroupsService;
import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class GroupApplicationServiceTest {

    private GroupsService groupsService;
    private GroupApplicationService service;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        groupsService = mock(GroupsService.class);
        service = new GroupApplicationService(
                groupsService,
                mock(HistorySystemLogsService.class),
                mock(cn.tolim.brainid.communal.data.authz.decision.AuthorizationVersionService.class),
                new AdminDtoMapper(JsonMapper.builder()
                        .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                        .build()));
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
    }

    @Test
    void existsUsesQueryResultInsteadOfNonNullContainer() {
        when(groupsService.query(any(Groups.class))).thenReturn(List.of());
        assertThat(service.exists(new GroupQuery(null, "missing", null, null,
                null, null, null, null, null, null), currentUser)).isFalse();

        when(groupsService.query(any(Groups.class))).thenReturn(List.of(new Groups()));
        assertThat(service.exists(new GroupQuery(null, "present", null, null,
                null, null, null, null, null, null), currentUser)).isTrue();
    }

    @Test
    void protectedGroupCannotBeDeletedByCode() {
        Groups group = new Groups();
        group.setId("group-1");
        group.setGroupCode("ROLE_ADMINISTRATORS");
        when(groupsService.get("group-1", "inst-1")).thenReturn(group);

        service.delete(List.of("group-1"), currentUser);

        verify(groupsService, never()).deleteById(anyString(), anyString());
    }

    @Test
    void crossTenantGroupReadIsRejected() {
        when(groupsService.get("group-1", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.get("group-1", currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Group was not found");
    }
}
