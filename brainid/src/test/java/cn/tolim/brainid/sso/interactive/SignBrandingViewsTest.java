package cn.tolim.brainid.sso.interactive;

import cn.tolim.brainid.communal.data.appbranding.AppLoginBranding;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class SignBrandingViewsTest {

    @Test
    void fromKeepsOnlyThePublicWhitelistFields() {
        AppLoginBranding branding = new AppLoginBranding(
                "app-1", "inst-1", "Portal", "https://cdn.example.com/logo.svg",
                "#ffffff", "#1f6feb", "Powered by BrainID", ".login-card { color: red; }",
                "admin", Instant.parse("2026-01-01T00:00:00Z"));

        SignBrandingViews.Branding view = SignBrandingViews.Branding.from(branding);

        assertThat(view.displayName()).isEqualTo("Portal");
        assertThat(view.logoUrl()).isEqualTo("https://cdn.example.com/logo.svg");
        assertThat(view.backgroundColor()).isEqualTo("#ffffff");
        assertThat(view.primaryColor()).isEqualTo("#1f6feb");
        assertThat(view.footerText()).isEqualTo("Powered by BrainID");
        assertThat(view.customCss()).isEqualTo(".login-card { color: red; }");
    }
}