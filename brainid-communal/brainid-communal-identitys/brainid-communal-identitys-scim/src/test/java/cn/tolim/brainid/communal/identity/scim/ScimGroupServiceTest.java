package cn.tolim.brainid.communal.identity.scim;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.idm.entity.GroupMember;
import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.GroupMemberService;
import cn.tolim.brainid.communal.data.idm.service.GroupsService;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.identity.scim.patch.ScimPatch;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.annotation.Transactional;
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

class ScimGroupServiceTest {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private final GroupsService groupsService = mock(GroupsService.class);
    private final GroupMemberService groupMemberService = mock(GroupMemberService.class);
    private final UserInfoService userInfoService = mock(UserInfoService.class);
    private final ScimGroupService service =
            new ScimGroupService(groupsService, groupMemberService, userInfoService);

    @Test
    void rejectsGroupsFromAnotherTenant() {
        when(groupsService.get("group-1", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.get("inst-1", "group-1"))
                .isInstanceOfSatisfying(NotFoundException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("SCIM_GROUP_NOT_FOUND"));
    }

    @Test
    void updatesTheGroupNameThroughThePatch() {
        when(groupsService.get("group-1", "inst-1")).thenReturn(group("group-1", "Operators"));
        when(groupsService.update(any(Groups.class))).thenReturn(true);

        service.patch("inst-1", "group-1", patch("""
                {"schemas":["urn:ietf:params:scim:api:messages:2.0:PatchOp"],
                 "operations":[{"op":"replace","path":"displayName","value":"Auditors"}]}
                """));

        ArgumentCaptor<Groups> captured = ArgumentCaptor.forClass(Groups.class);
        verify(groupsService).update(captured.capture());
        assertThat(captured.getValue().getGroupName()).isEqualTo("Auditors");
        assertThat(captured.getValue().getInstId()).isEqualTo("inst-1");
    }

    @Test
    void rejectsPatchesThatRemoveTheGroupName() {
        when(groupsService.get("group-1", "inst-1")).thenReturn(group("group-1", "Operators"));

        assertThatThrownBy(() -> service.patch("inst-1", "group-1", patch("""
                {"schemas":["urn:ietf:params:scim:api:messages:2.0:PatchOp"],
                 "operations":[{"op":"remove","path":"displayName"}]}
                """)))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("SCIM_GROUP_NAME_REQUIRED"));
        verify(groupsService, never()).update(any(Groups.class));
    }

    @Test
    void skipsMembersThatAreAlreadyAttached() {
        when(groupsService.get("group-1", "inst-1")).thenReturn(group("group-1", "Operators"));
        when(groupsService.update(any(Groups.class))).thenReturn(true);
        when(groupMemberService.queryMemberByGroupId("group-1", "inst-1"))
                .thenReturn(List.of(user("user-1")));

        service.patch("inst-1", "group-1", patch("""
                {"schemas":["urn:ietf:params:scim:api:messages:2.0:PatchOp"],
                 "operations":[{"op":"add","path":"members","value":[{"value":"user-1"}]}]}
                """));

        verify(groupMemberService, never()).insert(any(GroupMember.class));
    }

    @Test
    void failsThePatchWhenAMemberDoesNotExistInTheTenant() {
        when(groupsService.get("group-1", "inst-1")).thenReturn(group("group-1", "Operators"));
        when(groupsService.update(any(Groups.class))).thenReturn(true);
        when(groupMemberService.queryMemberByGroupId("group-1", "inst-1"))
                .thenReturn(List.of());
        when(userInfoService.get("user-9", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.patch("inst-1", "group-1", patch("""
                {"schemas":["urn:ietf:params:scim:api:messages:2.0:PatchOp"],
                 "operations":[{"op":"add","path":"members","value":[{"value":"user-9"}]}]}
                """)))
                .isInstanceOfSatisfying(NotFoundException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("SCIM_USER_NOT_FOUND"));
        // The group update ran first and is only undone by the surrounding transaction.
        verify(groupsService).update(any(Groups.class));
        verify(groupMemberService, never()).insert(any(GroupMember.class));
    }

    @Test
    void marksThePatchTransactionalSoMemberFailuresRollBackTheGroupUpdate() throws Exception {
        assertThat(ScimGroupService.class
                .getMethod("patch", String.class, String.class, ScimPatch.class)
                .isAnnotationPresent(Transactional.class)).isTrue();
    }

    @Test
    void deletesGroupsWithinTheTenantAndTheirMemberships() {
        when(groupsService.get("group-1", "inst-1")).thenReturn(group("group-1", "Operators"));
        when(groupsService.deleteById("group-1", "inst-1")).thenReturn(true);

        service.delete("inst-1", "group-1");

        verify(groupsService).deleteById("group-1", "inst-1");
        verify(groupMemberService).deleteByGroupId("group-1", "inst-1");
    }

    private static ScimPatch patch(String json) {
        return MAPPER.readValue(json, ScimPatch.class);
    }

    private static Groups group(String id, String name) {
        Groups group = new Groups(id);
        group.setGroupName(name);
        group.setInstId("inst-1");
        return group;
    }

    private static UserInfo user(String id) {
        UserInfo user = new UserInfo();
        user.setId(id);
        user.setDisplayName(id);
        user.setInstId("inst-1");
        return user;
    }
}