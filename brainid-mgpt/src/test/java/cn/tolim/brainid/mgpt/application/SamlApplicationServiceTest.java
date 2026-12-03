package cn.tolim.brainid.mgpt.application;

import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.communal.crypto.keystore.KeyStoreLoader;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.app.service.FileUploadService;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsSaml20DetailsService;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.authz.decision.AccessMode;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationVersionService;
import cn.tolim.brainid.communal.data.authz.decision.DataDefault;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SamlApplicationServiceTest {

    @Test
    void createBumpsTenantVersion() throws Exception {
        AppsService appsService = mock(AppsService.class);
        AppsSaml20DetailsService detailsService = mock(AppsSaml20DetailsService.class);
        AuthorizationVersionService versionService = mock(AuthorizationVersionService.class);
        when(detailsService.insert(any())).thenReturn(true);
        when(appsService.insertApp(any())).thenReturn(true);
        SamlApplicationService service = service(appsService, detailsService, versionService);

        service.create(applicationDetails(), currentUser());

        verify(versionService).bumpAll("inst-1", "app-1");
        ArgumentCaptor<Apps> captor = ArgumentCaptor.forClass(Apps.class);
        verify(appsService).insertApp(captor.capture());
        assertThat(captor.getValue().getAccessMode())
                .isEqualTo(AccessMode.RESTRICTED.name());
        assertThat(captor.getValue().getDataDefault())
                .isEqualTo(DataDefault.NONE.name());
    }

    @Test
    void updateBumpsTenantVersion() throws Exception {
        AppsService appsService = mock(AppsService.class);
        AppsSaml20DetailsService detailsService = mock(AppsSaml20DetailsService.class);
        AuthorizationVersionService versionService = mock(AuthorizationVersionService.class);
        Apps application = new Apps();
        application.setId("app-1");
        application.setInstId("inst-1");
        when(appsService.get("app-1")).thenReturn(application);
        when(detailsService.update(any())).thenReturn(true);
        when(appsService.updateApp(any())).thenReturn(true);
        SamlApplicationService service = service(appsService, detailsService, versionService);

        service.update(applicationDetails(), currentUser());

        verify(versionService).bumpTenant("inst-1");
    }

    @Test
    void deleteInvalidatesCachedApplicationDetails() {
        AppsService appsService = mock(AppsService.class);
        AppsSaml20DetailsService detailsService = mock(AppsSaml20DetailsService.class);
        Apps application = new Apps();
        application.setId("app-1");
        application.setInstId("inst-1");
        when(appsService.get("app-1")).thenReturn(application);
        when(detailsService.deleteBatch(List.of("app-1"))).thenReturn(true);
        when(appsService.deleteBatch(List.of("app-1"))).thenReturn(true);
        AuthorizationVersionService versionService = mock(AuthorizationVersionService.class);
        SamlApplicationService service = new SamlApplicationService(
                appsService,
                detailsService,
                mock(FileUploadService.class),
                mock(PasswordReciprocal.class),
                mock(KeyStoreLoader.class),
                new AdminDtoMapper(JsonMapper.builder()
                        .disable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
                        .build()),
                new ApplicationSecretGenerator(),
                versionService,
                mock(HistorySystemLogsService.class));
        UserInfo currentUser = new UserInfo();
        currentUser.setInstId("inst-1");

        service.delete(List.of("app-1"), currentUser);

        verify(appsService).invalidate("app-1");
        verify(versionService).bumpTenant("inst-1");
    }

    private static SamlApplicationService service(
            AppsService appsService,
            AppsSaml20DetailsService detailsService,
            AuthorizationVersionService versionService) {
        return new SamlApplicationService(
                appsService,
                detailsService,
                mock(FileUploadService.class),
                mock(PasswordReciprocal.class),
                mock(KeyStoreLoader.class),
                new AdminDtoMapper(JsonMapper.builder()
                        .disable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
                        .build()),
                new ApplicationSecretGenerator(),
                versionService,
                mock(HistorySystemLogsService.class));
    }

    private static ApplicationDetailsDto applicationDetails() throws Exception {
        return JsonMapper.builder()
                .disable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
                .build()
                .readValue("""
                        {"id":"app-1","appName":"SAML App","protocol":"saml20"}
                        """, ApplicationDetailsDto.class);
    }

    private static UserInfo currentUser() {
        UserInfo currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setInstId("inst-1");
        return currentUser;
    }
}
