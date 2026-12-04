package cn.tolim.brainid.mgpt.identity;

import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.app.entity.FileUpload;
import cn.tolim.brainid.communal.data.app.service.FileUploadService;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationVersionService;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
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
    private FileUploadService fileUploadService;
    private AuthorizationVersionService versionService;
    private UserApplicationService service;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        userInfoService = mock(UserInfoService.class);
        fileUploadService = mock(FileUploadService.class);
        versionService = mock(AuthorizationVersionService.class);
        service = new UserApplicationService(
                userInfoService,
                fileUploadService,
                mock(HistorySystemLogsService.class),
                versionService,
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

    @Test
    void createRejectsPictureUploadFromAnotherTenant() {
        when(fileUploadService.get("upload-1", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.create(userView("user-1", "upload-1"), currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Picture upload was not found");

        verify(userInfoService, never()).insert(any());
    }

    @Test
    void createRejectsPictureUploadOwnedByAnotherUser() {
        FileUpload upload = new FileUpload();
        upload.setCreatedBy("bob");
        upload.setUploaded(new byte[]{1});
        when(fileUploadService.get("upload-1", "inst-1")).thenReturn(upload);

        assertThatThrownBy(() -> service.create(userView("user-1", "upload-1"), currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Picture upload was not found");

        verify(fileUploadService, never()).delete(anyString(), anyString());
    }

    @Test
    void createConsumesPictureUploadWithinCurrentTenant() {
        FileUpload upload = new FileUpload();
        upload.setCreatedBy("admin");
        upload.setUploaded(new byte[]{1});
        when(fileUploadService.get("upload-1", "inst-1")).thenReturn(upload);
        when(userInfoService.insert(any())).thenReturn(true);

        service.create(userView("user-1", "upload-1"), currentUser);

        verify(fileUploadService).delete("upload-1", "inst-1");
        ArgumentCaptor<UserInfo> captor = ArgumentCaptor.forClass(UserInfo.class);
        verify(userInfoService).insert(captor.capture());
        assertThat(captor.getValue().getPicture()).containsExactly((byte) 1);
        assertThat(captor.getValue().getInstId()).isEqualTo("inst-1");
    }

    private UserView userView(String id, String pictureId) {
        return JsonMapper.builder().build().readValue(
                "{\"id\":\"" + id + "\",\"pictureId\":\"" + pictureId + "\"}",
                UserView.class);
    }
}
