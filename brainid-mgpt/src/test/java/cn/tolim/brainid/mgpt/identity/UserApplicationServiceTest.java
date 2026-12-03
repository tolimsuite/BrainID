package cn.tolim.brainid.mgpt.identity;

import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.app.service.FileUploadService;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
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

class UserApplicationServiceTest {

    private UserInfoService userInfoService;
    private UserApplicationService service;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        userInfoService = mock(UserInfoService.class);
        service = new UserApplicationService(
                userInfoService,
                mock(FileUploadService.class),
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
    void crossTenantUserReadIsRejected() {
        when(userInfoService.get("user-1", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.get("user-1", currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("User was not found");
    }

    @Test
    void deleteOnlyPassesCurrentTenantToPersistence() {
        when(userInfoService.deleteBatch(any(), anyString())).thenReturn(true);

        service.delete(List.of("user-1"), currentUser);

        verify(userInfoService).deleteBatch(List.of("user-1"), "inst-1");
    }

    @Test
    void changePasswordRejectsCrossTenantTarget() {
        when(userInfoService.get("user-1", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.changePassword(
                new UserChangePasswordRequest("user-1", null, "alice", null,
                        null, null, null, null, "old", "new", "new", null),
                currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("User was not found");
        verify(userInfoService, never()).changePassword(any(), org.mockito.ArgumentMatchers.eq(true));
    }

    @Test
    void fetchedUserDoesNotSerializeDecipherable() {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        user.setDecipherable("reversible-secret");
        when(userInfoService.fetchPageResults(any()))
                .thenReturn(new JpaPageResults<>(1, 10, 1L, List.of(user)));

        UserView view = service.fetch(new UserQuery(null, null, null, null, null,
                null, null, null, null, 1, 10, null, null, null, null), currentUser)
                .rows().get(0);
        String json = JsonMapper.builder().build().writeValueAsString(view);

        assertThat(json).doesNotContain("decipherable")
                .doesNotContain("reversible-secret");
    }
}
