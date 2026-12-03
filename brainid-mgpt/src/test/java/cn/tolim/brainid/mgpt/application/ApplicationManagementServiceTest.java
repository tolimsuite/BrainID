package cn.tolim.brainid.mgpt.application;

import cn.tolim.brainid.mgpt.application.manifest.ApplicationManifestSyncService;
import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.app.service.FileUploadService;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsAdaptersService;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.authz.decision.AccessMode;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationVersionService;
import cn.tolim.brainid.communal.data.authz.decision.DataDefault;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ApplicationManagementServiceTest {

    private AppsService appsService;
    private ApplicationManagementService service;
    private JsonMapper jsonMapper;
    private PasswordReciprocal passwordReciprocal;
    private AuthorizationVersionService versionService;
    private HistorySystemLogsService systemLogsService;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        appsService = mock(AppsService.class);
        jsonMapper = JsonMapper.builder()
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .disable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
                .build();
        passwordReciprocal = mock(PasswordReciprocal.class);
        versionService = mock(AuthorizationVersionService.class);
        systemLogsService = mock(HistorySystemLogsService.class);
        service = new ApplicationManagementService(
                appsService,
                mock(AppsAdaptersService.class),
                mock(FileUploadService.class),
                passwordReciprocal,
                new AdminDtoMapper(jsonMapper),
                new ApplicationSecretGenerator(),
                versionService,
                systemLogsService,
                mock(ApplicationManifestSyncService.class));
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
    }

    @Test
    void crossTenantApplicationReadIsRejected() {
        Apps application = application("app-1", "inst-2");
        when(appsService.get("app-1")).thenReturn(application);

        assertThatThrownBy(() -> service.get("app-1", currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Application not found");
    }

    @Test
    void crossTenantApplicationDeleteIsRejectedBeforeMutation() {
        when(appsService.get("app-1")).thenReturn(application("app-1", "inst-2"));

        assertThatThrownBy(() -> service.delete(List.of("app-1"), currentUser))
                .isInstanceOf(NotFoundException.class);
        verify(appsService, never()).deleteBatch(any());
    }

    @Test
    void applicationDetailMasksStoredSecrets() {
        Apps application = application("app-1", "inst-1");
        application.setSecret("cipher-secret");
        application.setSharedPassword("cipher-shared-password");
        when(appsService.get("app-1")).thenReturn(application);

        ApplicationDto view = service.get("app-1", currentUser);

        assertThat(view.secret()).isEqualTo("********");
        assertThat(view.sharedPassword()).isEqualTo("********");
    }

    @Test
    void applicationUpdatePreservesUnsuppliedSecretsStatusAndInvalidatesCache()
            throws Exception {
        Apps existing = application("app-1", "inst-1");
        existing.setSecret("stored-secret");
        existing.setSharedPassword("stored-shared-password");
        existing.setStatus(1);
        existing.setAccessMode(AccessMode.RESTRICTED.name());
        existing.setDataDefault(DataDefault.NONE.name());
        when(appsService.get("app-1")).thenReturn(existing);
        when(appsService.update(any(Apps.class))).thenReturn(true);
        ApplicationDto request = jsonMapper.readValue("""
                {"id":"app-1","appName":"Updated","protocol":"Basic"}
                """, ApplicationDto.class);

        service.update(request, currentUser);

        ArgumentCaptor<Apps> captor = ArgumentCaptor.forClass(Apps.class);
        verify(appsService).update(captor.capture());
        assertThat(captor.getValue().getSecret()).isEqualTo("stored-secret");
        assertThat(captor.getValue().getSharedPassword())
                .isEqualTo("stored-shared-password");
        assertThat(captor.getValue().getStatus()).isEqualTo(1);
        assertThat(captor.getValue().getAccessMode())
                .isEqualTo(AccessMode.RESTRICTED.name());
        assertThat(captor.getValue().getDataDefault())
                .isEqualTo(DataDefault.NONE.name());
        verify(appsService).invalidate("app-1");
    }

    @Test
    void extendAttributeUpdateBumpsTenantVersionAndAudits() throws Exception {
        Apps existing = application("app-1", "inst-1");
        when(appsService.get("app-1")).thenReturn(existing);
        when(appsService.updateExtendAttr(any(Apps.class))).thenReturn(true);
        ApplicationDto request = jsonMapper.readValue("""
                {"id":"app-1","appName":"Updated","protocol":"Basic"}
                """, ApplicationDto.class);

        service.updateExtendAttribute(request, currentUser);

        verify(versionService).bumpTenant("inst-1");
        verify(systemLogsService).insert(
                any(), any(), any(), any(), any(UserInfo.class));
    }

    @Test
    void applicationUpdateEncodesOnlyTheSuppliedSecret() throws Exception {
        Apps existing = application("app-1", "inst-1");
        existing.setSecret("stored-secret");
        existing.setSharedPassword("stored-shared-password");
        when(appsService.get("app-1")).thenReturn(existing);
        when(appsService.update(any(Apps.class))).thenReturn(true);
        when(passwordReciprocal.encode("new-secret")).thenReturn("encoded-new-secret");
        ApplicationDto request = jsonMapper.readValue("""
                {
                  "id": "app-1",
                  "appName": "Updated",
                  "protocol": "Basic",
                  "secret": "new-secret"
                }
                """, ApplicationDto.class);

        service.update(request, currentUser);

        ArgumentCaptor<Apps> captor = ArgumentCaptor.forClass(Apps.class);
        verify(appsService).update(captor.capture());
        assertThat(captor.getValue().getSecret()).isEqualTo("encoded-new-secret");
        assertThat(captor.getValue().getSharedPassword())
                .isEqualTo("stored-shared-password");
        verify(passwordReciprocal, never()).encode("stored-shared-password");
    }

    @Test
    void newApplicationDefaultsToRestrictedAndNoData() throws Exception {
        when(appsService.insert(any(Apps.class))).thenReturn(true);
        ApplicationDto request = jsonMapper.readValue("""
                {"id":"app-1","appName":"New App","protocol":"Basic"}
                """, ApplicationDto.class);

        service.create(request, currentUser);

        ArgumentCaptor<Apps> captor = ArgumentCaptor.forClass(Apps.class);
        verify(appsService).insert(captor.capture());
        assertThat(captor.getValue().getAccessMode())
                .isEqualTo(AccessMode.RESTRICTED.name());
        assertThat(captor.getValue().getDataDefault())
                .isEqualTo(DataDefault.NONE.name());
        verify(versionService).bumpAll("inst-1", "app-1");
    }

    private static Apps application(String id, String instId) {
        Apps application = new Apps();
        application.setId(id);
        application.setAppName("Demo");
        application.setProtocol("Basic");
        application.setInstId(instId);
        return application;
    }
}
