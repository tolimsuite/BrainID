package cn.tolim.brainid.mgpt.about;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringBootVersion;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AboutApplicationService {

    private static final String PRODUCT = "BrainID MGPT";
    private static final String EDITION = "Community Edition";

    private static final List<AboutViews.FeatureView> FEATURES = List.of(
            feature("users", "identity"),
            feature("organizations", "identity"),
            feature("groups", "identity"),
            feature("user-tags", "identity"),
            feature("invitations", "identity"),

            feature("oauth-oidc", "authentication"),
            feature("saml", "authentication"),
            feature("wsfed", "authentication"),
            feature("cas", "authentication"),
            feature("jwt", "authentication"),

            feature("upstream-idps", "federation"),
            feature("social-login", "federation"),
            feature("ldap", "federation"),
            feature("scim", "federation"),

            feature("rbac", "authorization"),
            feature("policies", "authorization"),
            feature("grants", "authorization"),
            feature("access-reviews", "authorization"),

            feature("mfa", "security"),
            feature("passkeys", "security"),
            feature("device-trust", "security"),
            feature("face-verification", "security"),
            feature("risk-rules", "security"),
            feature("signing-keys", "security"),
            feature("sessions", "security"),

            feature("audit-events", "operations"),
            feature("webhooks", "operations"),
            feature("event-sourcing", "operations"),
            feature("siem", "operations"),
            feature("notifications", "operations"),
            feature("migrations", "operations"),
            feature("radius", "operations"),
            feature("gdpr", "operations"),

            feature("quick-actions", "platform"),
            feature("app-catalog", "platform")
    );

    private final String version;

    public AboutApplicationService(
            @Value("${application.formatted-version:unknown}") String version) {
        this.version = version;
    }

    public AboutViews.AboutView about() {
        return new AboutViews.AboutView(
                PRODUCT,
                EDITION,
                version,
                ApiVersion.PREFIX,
                new AboutViews.RuntimeView(
                        System.getProperty("java.version"),
                        System.getProperty("java.vendor"),
                        SpringBootVersion.getVersion(),
                        System.getProperty("os.name") + " " + System.getProperty("os.version")),
                FEATURES);
    }

    private static AboutViews.FeatureView feature(String key, String category) {
        return new AboutViews.FeatureView(key, category);
    }
}