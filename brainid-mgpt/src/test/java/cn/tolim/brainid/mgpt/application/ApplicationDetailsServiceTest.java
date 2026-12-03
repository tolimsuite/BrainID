package cn.tolim.brainid.mgpt.application;

import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.app.service.FileUploadService;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.entity.AppsJwtDetails;
import cn.tolim.brainid.communal.data.apps.entity.BaseClientDetails;
import cn.tolim.brainid.communal.data.apps.service.AppsCasDetailsService;
import cn.tolim.brainid.communal.data.apps.service.AppsFormBasedDetailsService;
import cn.tolim.brainid.communal.data.apps.service.AppsJwtDetailsService;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.apps.service.AppsTokenBasedDetailsService;
import cn.tolim.brainid.communal.data.authz.decision.AccessMode;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationVersionService;
import cn.tolim.brainid.communal.data.authz.decision.DataDefault;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.protocol.oauth20.provider.client.JdbcClientDetailsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ApplicationDetailsServiceTest {

    private AppsService appsService;
    private AppsJwtDetailsService jwtDetailsService;
    private JdbcClientDetailsService clientDetailsService;
    private PasswordReciprocal passwordReciprocal;
    private AuthorizationVersionService versionService;
    private ApplicationDetailsService service;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        appsService = mock(AppsService.class);
        jwtDetailsService = mock(AppsJwtDetailsService.class);
        clientDetailsService = mock(JdbcClientDetailsService.class);
        passwordReciprocal = mock(PasswordReciprocal.class);
        versionService = mock(AuthorizationVersionService.class);
        service = new ApplicationDetailsService(
                appsService,
                mock(AppsCasDetailsService.class),
                mock(AppsFormBasedDetailsService.class),
                jwtDetailsService,
                mock(AppsTokenBasedDetailsService.class),
                clientDetailsService,
                mock(FileUploadService.class),
                passwordReciprocal,
                new AdminDtoMapper(JsonMapper.builder()
                        .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                        .disable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
                        .build()),
                new ApplicationSecretGenerator(),
                versionService,
                mock(HistorySystemLogsService.class));
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
    }

    @Test
    void applicationDetailsReadRejectsCrossTenantApplication() {
        Apps application = new Apps();
        application.setId("app-1");
        application.setInstId("inst-2");
        when(appsService.get("app-1")).thenReturn(application);

        assertThatThrownBy(() -> service.get(ApplicationProtocol.JWT, "app-1", currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Application not found");
    }

    @Test
    void applicationDetailsMaskAllStoredSecrets() {
        Apps application = new Apps();
        application.setId("app-1");
        application.setInstId("inst-1");
        when(appsService.get("app-1")).thenReturn(application);
        AppsJwtDetails details = new AppsJwtDetails();
        details.setId("app-1");
        details.setSecret("cipher-secret");
        details.setSharedPassword("cipher-shared-password");
        details.setAlgorithmKey("cipher-algorithm-key");
        details.setSignatureKey("cipher-signature-key");
        when(jwtDetailsService.get(anyString(), anyBoolean())).thenReturn(details);

        ApplicationDetailsDto view = service.get(
                ApplicationProtocol.JWT, "app-1", currentUser);

        assertThat(view.secret()).isEqualTo("********");
        assertThat(view.sharedPassword()).isEqualTo("********");
        assertThat(view.algorithmKey()).isEqualTo("********");
        assertThat(view.signatureKey()).isEqualTo("********");
    }

    @Test
    void applicationDetailsUpdateEncodesOnlySuppliedCredentials() throws Exception {
        Apps application = new Apps();
        application.setId("app-1");
        application.setInstId("inst-1");
        application.setSecret("cipher-secret");
        application.setSharedPassword("cipher-shared-password");
        when(appsService.get("app-1")).thenReturn(application);
        AppsJwtDetails existingDetails = new AppsJwtDetails();
        existingDetails.setId("app-1");
        existingDetails.setAlgorithmKey("existing-algorithm-key");
        existingDetails.setSignatureKey("existing-signature-key");
        when(jwtDetailsService.get("app-1", false)).thenReturn(existingDetails);
        when(jwtDetailsService.update(any(AppsJwtDetails.class))).thenReturn(true);
        when(appsService.updateApp(any(Apps.class))).thenReturn(true);
        when(passwordReciprocal.encode("new-secret")).thenReturn("encoded-new-secret");
        ApplicationDetailsDto request = JsonMapper.builder()
                .disable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
                .build()
                .readValue("""
                        {
                          "id": "app-1",
                          "appName": "app",
                          "protocol": "jwt",
                          "secret": "new-secret"
                        }
                        """, ApplicationDetailsDto.class);

        service.update(ApplicationProtocol.JWT, request, currentUser);

        ArgumentCaptor<AppsJwtDetails> captor =
                ArgumentCaptor.forClass(AppsJwtDetails.class);
        verify(jwtDetailsService).update(captor.capture());
        assertThat(captor.getValue().getSecret()).isEqualTo("encoded-new-secret");
        assertThat(captor.getValue().getSharedPassword())
                .isEqualTo("cipher-shared-password");
        assertThat(captor.getValue().getAlgorithmKey())
                .isEqualTo("existing-algorithm-key");
        assertThat(captor.getValue().getSignatureKey())
                .isEqualTo("existing-signature-key");
        verify(passwordReciprocal, never()).encode("cipher-shared-password");
        verify(versionService).bumpTenant("inst-1");
    }

    @Test
    void oauthClientCreationPassesRawSecretExactlyOnce() throws Exception {
        when(passwordReciprocal.encode("new-secret")).thenReturn("encoded-new-secret");
        when(appsService.insertApp(any(Apps.class))).thenReturn(true);
        ApplicationDetailsDto request = JsonMapper.builder()
                .disable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
                .build()
                .readValue("""
                        {
                          "id": "app-1",
                          "appName": "app",
                          "protocol": "oauth20",
                          "secret": "new-secret"
                        }
                        """, ApplicationDetailsDto.class);

        service.create(ApplicationProtocol.OAUTH20, request, currentUser);

        ArgumentCaptor<BaseClientDetails> clientCaptor =
                ArgumentCaptor.forClass(BaseClientDetails.class);
        verify(clientDetailsService).addClientDetails(clientCaptor.capture());
        assertThat(clientCaptor.getValue().getClientSecret()).isEqualTo("new-secret");

        ArgumentCaptor<Apps> appCaptor = ArgumentCaptor.forClass(Apps.class);
        verify(appsService).insertApp(appCaptor.capture());
        assertThat(appCaptor.getValue().getSecret()).isEqualTo("encoded-new-secret");
        assertThat(appCaptor.getValue().getAccessMode())
                .isEqualTo(AccessMode.RESTRICTED.name());
        assertThat(appCaptor.getValue().getDataDefault())
                .isEqualTo(DataDefault.NONE.name());
        verify(versionService).bumpAll("inst-1", "app-1");
    }

    @Test
    void oauthClientUpdatePassesOnlyNewRawSecretAndDoesNotRecodeOmittedSecret()
            throws Exception {
        Apps application = new Apps();
        application.setId("app-1");
        application.setInstId("inst-1");
        application.setSecret("encoded-existing-secret");
        when(appsService.get("app-1")).thenReturn(application);
        BaseClientDetails client = new BaseClientDetails();
        client.setClientId("app-1");
        client.setClientSecret("encoded-existing-secret");
        when(clientDetailsService.loadClientByClientId("app-1", false)).thenReturn(client);
        when(appsService.updateApp(any(Apps.class))).thenReturn(true);
        when(passwordReciprocal.encode("new-secret")).thenReturn("encoded-new-secret");

        ApplicationDetailsDto update = JsonMapper.builder()
                .disable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
                .build()
                .readValue("""
                        {
                          "id": "app-1",
                          "appName": "app",
                          "protocol": "oauth20",
                          "secret": "new-secret"
                        }
                        """, ApplicationDetailsDto.class);
        service.update(ApplicationProtocol.OAUTH20, update, currentUser);
        verify(clientDetailsService).updateClientSecret("app-1", "new-secret");

        ApplicationDetailsDto omitted = JsonMapper.builder()
                .disable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
                .build()
                .readValue("""
                        {
                          "id": "app-1",
                          "appName": "app",
                          "protocol": "oauth20"
                        }
                        """, ApplicationDetailsDto.class);
        service.update(ApplicationProtocol.OAUTH20, omitted, currentUser);
        verify(clientDetailsService, times(1)).updateClientSecret(anyString(), anyString());
        verify(clientDetailsService).updateClientSecret("app-1", "new-secret");
        verify(versionService, times(2)).bumpTenant("inst-1");
    }

    @Test
    void applicationDeleteBumpsTenantVersion() {
        Apps application = new Apps();
        application.setId("app-1");
        application.setInstId("inst-1");
        when(appsService.get("app-1")).thenReturn(application);
        when(jwtDetailsService.deleteBatch(List.of("app-1"))).thenReturn(true);
        when(appsService.deleteBatch(List.of("app-1"))).thenReturn(true);

        service.delete(ApplicationProtocol.JWT, List.of("app-1"), currentUser);

        verify(versionService).bumpTenant("inst-1");
    }
}
