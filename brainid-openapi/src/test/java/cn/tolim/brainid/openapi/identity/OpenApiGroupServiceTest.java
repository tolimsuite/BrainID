package cn.tolim.brainid.openapi.identity;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.idm.entity.GroupMember;
import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.GroupMemberService;
import cn.tolim.brainid.communal.data.idm.service.GroupsService;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OpenApiGroupServiceTest {

    private final GroupsService groupsService = mock(GroupsService.class);
    private final GroupMemberService groupMemberService = mock(GroupMemberService.class);
    private final UserInfoService userInfoService = mock(UserInfoService.class);
    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final OpenApiGroupService service = new OpenApiGroupService(
            groupsService, groupMemberService, userInfoService, jdbcTemplate);

    @Test
    void rejectsGroupsFromAnotherTenant() {
        when(groupsService.get("group-1", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.get("inst-1", "group-1"))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("group-1");
    }

    @Test
    void skipsMembersThatAreAlreadyStored() {
        when(groupsService.get("group-1", "inst-1")).thenReturn(new Groups("group-1"));
        when(userInfoService.get("user-1", "inst-1")).thenReturn(user("user-1"));
        when(groupMemberService.findOne(anyString(), any(Object[].class), any(int[].class)))
                .thenReturn(new GroupMember("group-1", "user-1", "USER", "inst-1"));
        stubEmptyMemberPage();

        service.addMembers("inst-1", "group-1",
                new GroupMemberAddRequest(List.of("user-1"), null));

        verify(groupMemberService, never()).insert(any(GroupMember.class));
    }

    @Test
    void addsOnlyTheMembersThatAreNotStoredYet() {
        when(groupsService.get("group-1", "inst-1")).thenReturn(new Groups("group-1"));
        when(userInfoService.get("user-1", "inst-1")).thenReturn(user("user-1"));
        when(userInfoService.get("user-2", "inst-1")).thenReturn(user("user-2"));
        when(groupMemberService.findOne(anyString(), any(Object[].class), any(int[].class)))
                .thenReturn(new GroupMember("group-1", "user-1", "USER", "inst-1"))
                .thenReturn(null);
        when(groupMemberService.insert(any(GroupMember.class))).thenReturn(true);
        stubEmptyMemberPage();

        service.addMembers("inst-1", "group-1",
                new GroupMemberAddRequest(List.of("user-1", "user-2"), null));

        verify(groupMemberService, times(1)).insert(any(GroupMember.class));
    }

    @Test
    void rejectsMembersFromAnotherTenant() {
        when(groupsService.get("group-1", "inst-1")).thenReturn(new Groups("group-1"));
        when(userInfoService.get("user-9", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.addMembers("inst-1", "group-1",
                new GroupMemberAddRequest(List.of("user-9"), null)))
                .isInstanceOfSatisfying(NotFoundException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("GROUP_MEMBER_NOT_FOUND"));
        verify(groupMemberService, never()).insert(any(GroupMember.class));
    }

    @Test
    void translatesDuplicateMembershipWritesToAConflict() {
        when(groupsService.get("group-1", "inst-1")).thenReturn(new Groups("group-1"));
        when(userInfoService.get("user-1", "inst-1")).thenReturn(user("user-1"));
        when(groupMemberService.findOne(anyString(), any(Object[].class), any(int[].class)))
                .thenReturn(null);
        when(groupMemberService.insert(any(GroupMember.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate membership"));

        assertThatThrownBy(() -> service.addMembers("inst-1", "group-1",
                new GroupMemberAddRequest(List.of("user-1"), null)))
                .isInstanceOfSatisfying(ConflictException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("GROUP_MEMBER_CONFLICT"));
    }

    private void stubEmptyMemberPage() {
        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class), any(), any()))
                .thenReturn(0L);
        when(jdbcTemplate.query(anyString(),
                org.mockito.ArgumentMatchers.<RowMapper<GroupMemberView>>any(), any(), any()))
                .thenReturn(List.of());
    }

    private static UserInfo user(String id) {
        UserInfo user = new UserInfo();
        user.setId(id);
        user.setUsername(id);
        user.setInstId("inst-1");
        return user;
    }
}