package cn.tolim.brainid.sso.interactive;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SignBrandingControllerTest {

    private final SignBrandingService brandingService = mock(SignBrandingService.class);

    private final SignBrandingController controller =
            new SignBrandingController(brandingService);

    @Test
    void brandingWrapsThePublicBrandingInTheSignEnvelope() {
        SignBrandingViews.Branding branding = new SignBrandingViews.Branding(
                "Portal", "https://cdn.example.com/logo.svg", "#ffffff", "#1f6feb",
                "Powered by BrainID", null);
        when(brandingService.loginBranding("app-1")).thenReturn(branding);

        SignViews.Envelope<SignBrandingViews.Branding> result = controller.branding("app-1");

        assertThat(result.code()).isZero();
        assertThat(result.data()).isEqualTo(branding);
    }
}