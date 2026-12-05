package cn.tolim.brainid.mgpt.group;

import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.eventsourcing.Actor;
import cn.tolim.brainid.communal.data.eventsourcing.ActorResolver;
import cn.tolim.brainid.communal.data.eventsourcing.group.GroupCommandService;
import cn.tolim.brainid.communal.data.eventsourcing.group.GroupMemberRef;
import cn.tolim.brainid.communal.data.idm.entity.GroupMember;
import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.GroupMemberService;
import cn.tolim.brainid.communal.data.idm.service.GroupsService;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class GroupMemberApplicationServiceTest {

    private static final Actor ACTOR = new Actor("admin-1", "admin");

    private GroupMemberService groupMemberService;
    private GroupsService groupsService;
    private UserInfoService userInfoService;
    private GroupCommandService groupCommandService;
    private GroupMemberApplicationService service;
    private AdminDtoMapper dtoMapper;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        groupMemberService = mock(GroupMemberService.class);
        groupsService = mock(GroupsService.class);
        userInfoService = mock(UserInfoService.class);
        groupCommandService = mock(GroupCommandService.class);
        ActorResolver actorResolver = mock(ActorResolver.class);
        when(actorResolver.resolve()).thenReturn(ACTOR);
        dtoMapper = new AdminDtoMapper(JsonMapper.builder()
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .disable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
                .build());
        service = new GroupMemberApplicationService(groupMemberService, groupsService,
                userInfoService, dtoMapper, groupCommandService, actorResolver);
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
    }

    @Test
    void addMembersAppendsOneEventPerRequestedUser() {
        when(groupsService.get("group-1", "inst-1")).thenReturn(new Groups("group-1"));
        when(userInfoService.get("user-1", "inst-1")).thenReturn(new UserInfo());
        when(userInfoService.get("user-2", "inst-1")).thenReturn(new UserInfo());

        service.addMembers(memberView(Map.of("groupId", "group-1",
                "memberId", "user-1,user-2")), currentUser);

        ArgumentCaptor<List<GroupMemberRef>> members = refsCaptor();
        verify(groupCommandService).addMembers(eq("inst-1"), eq("group-1"), members.capture(),
                eq(ACTOR));
        assertThat(members.getValue()).extracting(GroupMemberRef::memberId)
                .containsExactly("user-1", "user-2");
        assertThat(members.getValue()).extracting(GroupMemberRef::type)
                .containsOnly("USER");
    }

    @Test
    void addMembersRejectsAnUnknownUserBeforeAppending() {
        when(groupsService.get("group-1", "inst-1")).thenReturn(new Groups("group-1"));
        when(userInfoService.get("user-1", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.addMembers(
                memberView(Map.of("groupId", "group-1", "memberId", "user-1")), currentUser))
                .isInstanceOfSatisfying(NotFoundException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("USER_NOT_FOUND"));
        verify(groupCommandService, never()).addMembers(anyString(), anyString(), anyList(),
                any());
    }

    @Test
    void addMemberToGroupsAppendsOneEventPerGroup() {
        UserInfo user = new UserInfo();
        user.setId("user-9");
        user.setDisplayName("Sara");
        when(userInfoService.findByUsernameAndInstId("sara", "inst-1")).thenReturn(user);
        when(groupsService.get("group-1", "inst-1")).thenReturn(new Groups("group-1"));
        when(groupsService.get("group-2", "inst-1")).thenReturn(new Groups("group-2"));

        service.addMemberToGroups(memberView(Map.of("username", "sara",
                "groupId", "group-1,group-2")), currentUser);

        ArgumentCaptor<List<GroupMemberRef>> members = refsCaptor();
        verify(groupCommandService, org.mockito.Mockito.times(2))
                .addMembers(eq("inst-1"), anyString(), members.capture(), eq(ACTOR));
        assertThat(members.getAllValues()).hasSize(2);
        assertThat(members.getAllValues().getFirst())
                .extracting(GroupMemberRef::memberId).containsExactly("user-9");
    }

    @Test
    void deleteAppendsOneRemovalCommandPerGroup() {
        when(groupMemberService.get("member-1", "inst-1"))
                .thenReturn(member("member-1", "group-1", "user-1"));
        when(groupMemberService.get("member-2", "inst-1"))
                .thenReturn(member("member-2", "group-1", "user-2"));

        service.delete(List.of("member-1", "member-2"), currentUser);

        ArgumentCaptor<List<GroupMemberRef>> members = refsCaptor();
        verify(groupCommandService).removeMembers(eq("inst-1"), eq("group-1"), members.capture(),
                eq(ACTOR));
        assertThat(members.getValue()).extracting(GroupMemberRef::memberId)
                .containsExactly("user-1", "user-2");
        verify(groupMemberService, never()).delete(anyString());
    }

    @Test
    void deleteRejectsAnUnknownMemberRow() {
        when(groupMemberService.get("member-1", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.delete(List.of("member-1"), currentUser))
                .isInstanceOfSatisfying(NotFoundException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("GROUP_MEMBER_NOT_FOUND"));
        verifyNoInteractions(groupCommandService);
    }

    private GroupMemberView memberView(Map<String, Object> values) {
        return dtoMapper.entity(values, GroupMemberView.class);
    }

    private static GroupMember member(String id, String groupId, String memberId) {
        GroupMember member = new GroupMember(groupId, "Group " + groupId, memberId, null, "USER",
                "inst-1");
        member.setId(id);
        return member;
    }

    @SuppressWarnings("unchecked")
    private static ArgumentCaptor<List<GroupMemberRef>> refsCaptor() {
        return (ArgumentCaptor<List<GroupMemberRef>>) (ArgumentCaptor<?>) ArgumentCaptor
                .forClass(List.class);
    }
}