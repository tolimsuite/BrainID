package cn.tolim.brainid.mgpt.application;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.appbranding.AppLoginBranding;
import cn.tolim.brainid.communal.data.appbranding.AppLoginBrandingDraft;
import cn.tolim.brainid.communal.data.appbranding.AppLoginBrandingService;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.mgpt.authorization.ConsoleScopeGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ApplicationLoginBrandingServiceTest {

    private AppsService appsService;
    private AppLoginBrandingService brandingService;
    private ApplicationLoginBrandingService service;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        appsService = mock(AppsService.class);
        brandingService = mock(AppLoginBrandingService.class);
        service = new ApplicationLoginBrandingService(
                appsService, mock(ConsoleScopeGuard.class), brandingService);
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
    }

    @Test
    void getRejectsApplicationsOfAnotherTenant() {
        when(appsService.get("app-1")).thenReturn(application("app-1", "inst-2"));

        assertThatThrownBy(() -> service.get("app-1", currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Application not found");
        verify(brandingService, never()).find(anyString(), anyString());
    }

    @Test
    void saveRejectsApplicationsOfAnotherTenantBeforeWriting() {
        when(appsService.get("app-1")).thenReturn(application("app-1", "inst-2"));

        assertThatThrownBy(() -> service.save("app-1", update("Portal"), currentUser))
                .isInstanceOf(NotFoundException.class);
        verify(brandingService, never()).save(anyString(), anyString(), anyString(), any());
    }

    @Test
    void getFailsWhenBrandingWasNeverConfigured() {
        when(appsService.get("app-1")).thenReturn(application("app-1", "inst-1"));
        when(brandingService.find("inst-1", "app-1")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get("app-1", currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Login branding is not configured");
    }

    @Test
    void getReturnsTheStoredBrandingForTheCallersTenant() {
        when(appsService.get("app-1")).thenReturn(application("app-1", "inst-1"));
        when(brandingService.find("inst-1", "app-1")).thenReturn(Optional.of(branding()));

        ApplicationLoginBrandingViews.View view = service.get("app-1", currentUser);

        assertThat(view.appId()).isEqualTo("app-1");
        assertThat(view.instId()).isEqualTo("inst-1");
        assertThat(view.displayName()).isEqualTo("Portal");
        assertThat(view.primaryColor()).isEqualTo("#1f6feb");
    }

    @Test
    void saveUsesTheCallersTenantAndWritesTheDraft() {
        when(appsService.get("app-1")).thenReturn(application("app-1", "inst-1"));
        when(brandingService.save(eq("inst-1"), eq("app-1"), eq("admin"), any()))
                .thenReturn(branding());

        ApplicationLoginBrandingViews.View view = service.save("app-1", update("Portal"),
                currentUser);

        ArgumentCaptor<AppLoginBrandingDraft> captured =
                ArgumentCaptor.forClass(AppLoginBrandingDraft.class);
        verify(brandingService).save(eq("inst-1"), eq("app-1"), eq("admin"),
                captured.capture());
        assertThat(captured.getValue().displayName()).isEqualTo("Portal");
        assertThat(captured.getValue().footerText()).isEqualTo("Powered by BrainID");
        assertThat(view.displayName()).isEqualTo("Portal");
    }

    private static ApplicationLoginBrandingViews.Update update(String displayName) {
        return new ApplicationLoginBrandingViews.Update(displayName, null, null, null,
                "Powered by BrainID", null);
    }

    private static Apps application(String id, String instId) {
        Apps application = new Apps();
        application.setId(id);
        application.setInstId(instId);
        return application;
    }

    private static AppLoginBranding branding() {
        return new AppLoginBranding("app-1", "inst-1", "Portal", null, null,
                "#1f6feb", "Powered by BrainID", null, "admin",
                Instant.parse("2026-01-01T00:00:00Z"));
    }
}