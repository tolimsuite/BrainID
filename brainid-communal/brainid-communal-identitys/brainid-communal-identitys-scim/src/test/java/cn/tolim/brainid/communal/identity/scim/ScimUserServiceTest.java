package cn.tolim.brainid.communal.identity.scim;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.GroupsService;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.identity.scim.patch.ScimPatch;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ScimUserServiceTest {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private final UserInfoService userInfoService = mock(UserInfoService.class);
    private final GroupsService groupsService = mock(GroupsService.class);
    private final ScimUserService service =
            new ScimUserService(userInfoService, groupsService);

    @Test
    void rejectsUsersFromAnotherTenant() {
        when(userInfoService.get("user-1", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.get("inst-1", "user-1"))
                .isInstanceOfSatisfying(NotFoundException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("SCIM_USER_NOT_FOUND"));
    }

    @Test
    void rejectsRenamingToAUserNameOwnedByAnotherUser() {
        UserInfo existing = user("user-1", "alice");
        when(userInfoService.get("user-1", "inst-1")).thenReturn(existing);
        when(userInfoService.findByUsernameAndInstId("bob", "inst-1"))
                .thenReturn(user("user-2", "bob"));

        assertThatThrownBy(() -> service.patch("inst-1", "user-1", patch("""
                {"schemas":["urn:ietf:params:scim:api:messages:2.0:PatchOp"],
                 "operations":[{"op":"replace","path":"userName","value":"bob"}]}
                """)))
                .isInstanceOfSatisfying(ConflictException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("SCIM_USERNAME_CONFLICT"));
        verify(userInfoService, never()).update(any(UserInfo.class));
    }

    @Test
    void clearsRemovedAttributesInsteadOfSkippingThem() {
        UserInfo existing = user("user-1", "alice");
        existing.setDisplayName("Alice");
        existing.setJobTitle("Engineer");
        existing.setEmail("alice@example.com");
        existing.setWorkEmail("alice@work.example.com");
        existing.setMobile("13800000000");
        existing.setGivenName("Alice");
        when(userInfoService.get("user-1", "inst-1")).thenReturn(existing);
        when(userInfoService.findByUsernameAndInstId("alice", "inst-1"))
                .thenReturn(existing);
        when(userInfoService.update(any(UserInfo.class))).thenReturn(true);

        service.patch("inst-1", "user-1", patch("""
                {"schemas":["urn:ietf:params:scim:api:messages:2.0:PatchOp"],
                 "operations":[
                   {"op":"remove","path":"title"},
                   {"op":"remove","path":"emails[type eq \\"work\\"].value"},
                   {"op":"remove","path":"phoneNumbers[type eq \\"mobile\\"].value"}]}
                """));

        ArgumentCaptor<UserInfo> captured = ArgumentCaptor.forClass(UserInfo.class);
        verify(userInfoService).update(captured.capture());
        UserInfo update = captured.getValue();
        assertThat(update.getJobTitle()).isEmpty();
        assertThat(update.getWorkEmail()).isEmpty();
        assertThat(update.getMobile()).isEmpty();
        assertThat(update.getEmail()).isEqualTo("alice@example.com");
        assertThat(update.getDisplayName()).isEqualTo("Alice");
        assertThat(update.getGivenName()).isEqualTo("Alice");
    }

    @Test
    void rejectsBlankUserNamesInPatches() {
        UserInfo existing = user("user-1", "alice");
        when(userInfoService.get("user-1", "inst-1")).thenReturn(existing);

        assertThatThrownBy(() -> service.patch("inst-1", "user-1", patch("""
                {"schemas":["urn:ietf:params:scim:api:messages:2.0:PatchOp"],
                 "operations":[{"op":"replace","path":"userName","value":" "}]}
                """)))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("SCIM_INVALID_VALUE"));
    }

    @Test
    void rejectsPatchesForUsersFromAnotherTenant() {
        when(userInfoService.get("user-1", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.patch("inst-1", "user-1", patch("""
                {"schemas":["urn:ietf:params:scim:api:messages:2.0:PatchOp"],
                 "operations":[{"op":"replace","path":"displayName","value":"Alice"}]}
                """)))
                .isInstanceOf(NotFoundException.class);
        verify(userInfoService, never()).update(any(UserInfo.class));
    }

    @Test
    void deletesUsersWithinTheAuthenticatedTenant() {
        when(userInfoService.get("user-1", "inst-1")).thenReturn(user("user-1", "alice"));
        when(userInfoService.delete("user-1", "inst-1")).thenReturn(true);

        service.delete("inst-1", "user-1");

        verify(userInfoService).delete("user-1", "inst-1");
    }

    private static ScimPatch patch(String json) {
        return MAPPER.readValue(json, ScimPatch.class);
    }

    private static UserInfo user(String id, String username) {
        UserInfo user = new UserInfo();
        user.setId(id);
        user.setUsername(username);
        user.setInstId("inst-1");
        user.setStatus(1);
        return user;
    }
}