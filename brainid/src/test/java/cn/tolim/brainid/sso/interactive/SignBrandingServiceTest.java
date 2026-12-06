package cn.tolim.brainid.sso.interactive;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.appbranding.AppLoginBranding;
import cn.tolim.brainid.communal.data.appbranding.AppLoginBrandingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SignBrandingServiceTest {

    private AppLoginBrandingService brandingService;

    private SignBrandingService service;

    @BeforeEach
    void setUp() {
        brandingService = mock(AppLoginBrandingService.class);
        service = new SignBrandingService(brandingService);
    }

    @Test
    void loginBrandingReturnsTheConfiguredBranding() {
        when(brandingService.findForLogin("app-1")).thenReturn(Optional.of(
                new AppLoginBranding("app-1", "inst-1", "Portal", null, null,
                        "#1f6feb", null, null, "admin", null)));

        SignBrandingViews.Branding branding = service.loginBranding("app-1");

        assertThat(branding.displayName()).isEqualTo("Portal");
        assertThat(branding.primaryColor()).isEqualTo("#1f6feb");
    }

    @Test
    void loginBrandingFailsWhenTheApplicationHasNoBranding() {
        when(brandingService.findForLogin("app-1")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.loginBranding("app-1"))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Login branding is not configured");
    }
}