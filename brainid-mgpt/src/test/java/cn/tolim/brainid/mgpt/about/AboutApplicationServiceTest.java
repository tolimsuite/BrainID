package cn.tolim.brainid.mgpt.about;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AboutApplicationServiceTest {

    @Test
    void aboutReportsTheProductVersionAndBackendFeatures() {
        AboutApplicationService service = new AboutApplicationService("1.2.3");

        AboutViews.AboutView about = service.about();

        assertThat(about.product()).isEqualTo("BrainID MGPT");
        assertThat(about.edition()).isEqualTo("Community Edition");
        assertThat(about.version()).isEqualTo("1.2.3");
        assertThat(about.apiVersion()).isEqualTo(ApiVersion.PREFIX);
        assertThat(about.runtime().javaVersion()).isNotBlank();
        assertThat(about.features()).extracting(AboutViews.FeatureView::key)
                .contains("oauth-oidc", "policies", "audit-events", "quick-actions");
        assertThat(about.features()).extracting(AboutViews.FeatureView::category)
                .contains("identity", "authentication", "federation", "authorization",
                        "security", "operations", "platform");
    }
}