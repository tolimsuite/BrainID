package cn.tolim.brainid.protocol.oauth2.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import org.junit.jupiter.api.Test;

class OAuth2ProtocolPropertiesTest {

    @Test
    void normalizesIssuerAndAppliesDefaults() {
        OAuth2ProtocolProperties properties = new OAuth2ProtocolProperties(
                "https://sso.example.com/", null, null, null, false, null);

        assertThat(properties.issuer()).isEqualTo("https://sso.example.com");
        assertThat(properties.signingKeyId()).isEqualTo(OAuth2ProtocolProperties.DEFAULT_SIGNING_KEY_ID);
        assertThat(properties.loginPage()).isEqualTo("/login");
        assertThat(properties.tokenName()).isNull();
        assertThat(properties.requireConsent()).isFalse();
        assertThat(properties.consentPage()).isEqualTo(ApiVersion.path("oauth2/consent"));
    }

    @Test
    void stripsTrailingSlashesFromIssuerWithAPath() {
        OAuth2ProtocolProperties properties = new OAuth2ProtocolProperties(
                "https://sso.example.com/auth//", null, "/login", null, false, null);

        assertThat(properties.issuer()).isEqualTo("https://sso.example.com/auth");
    }

    @Test
    void rejectsMissingIssuer() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new OAuth2ProtocolProperties(null, null, null, null, false, null))
                .withMessage("brainid.oauth2.issuer must not be blank");
    }

    @Test
    void rejectsRelativeIssuer() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new OAuth2ProtocolProperties("/sso", null, null, null, false, null))
                .withMessageContaining("must be an absolute http(s) URL without query or fragment");
    }

    @Test
    void rejectsIssuerWithQuery() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new OAuth2ProtocolProperties(
                        "https://sso.example.com?tenant=1", null, null, null, false, null))
                .withMessageContaining("must be an absolute http(s) URL without query or fragment");
    }

    @Test
    void rejectsIssuerWithFragment() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new OAuth2ProtocolProperties(
                        "https://sso.example.com#fragment", null, null, null, false, null))
                .withMessageContaining("must be an absolute http(s) URL without query or fragment");
    }

    @Test
    void defaultsBlankSigningKeyId() {
        OAuth2ProtocolProperties properties = new OAuth2ProtocolProperties(
                "https://sso.example.com", "  ", null, null, false, null);

        assertThat(properties.signingKeyId()).isEqualTo(OAuth2ProtocolProperties.DEFAULT_SIGNING_KEY_ID);
    }

    @Test
    void rejectsProtocolRelativeLoginPage() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new OAuth2ProtocolProperties(
                        "https://sso.example.com", null, "//evil.example/login", null, false, null))
                .withMessageContaining("must be a local path or absolute http(s) URL");
    }

    @Test
    void rejectsLoginPageWithoutLeadingSlash() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new OAuth2ProtocolProperties(
                        "https://sso.example.com", null, "login", null, false, null))
                .withMessageContaining("must be a local path or absolute http(s) URL");
    }

    @Test
    void rejectsLoginPageWithControlCharacters() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new OAuth2ProtocolProperties(
                        "https://sso.example.com", null, "/login\r\nLocation: https://evil.example", null, false, null))
                .withMessageContaining("contains a control character");
    }

    @Test
    void acceptsAbsoluteLoginPage() {
        OAuth2ProtocolProperties properties = new OAuth2ProtocolProperties(
                "https://sso.example.com", null, "https://accounts.example.com/login", null, false, null);

        assertThat(properties.loginPage()).isEqualTo("https://accounts.example.com/login");
    }

    @Test
    void acceptsCustomConsentPage() {
        OAuth2ProtocolProperties properties = new OAuth2ProtocolProperties(
                "https://sso.example.com", null, null, null, true, "/consent");

        assertThat(properties.requireConsent()).isTrue();
        assertThat(properties.consentPage()).isEqualTo("/consent");
    }

    @Test
    void rejectsInvalidTokenName() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new OAuth2ProtocolProperties(
                        "https://sso.example.com", null, null, "bad name", false, null))
                .withMessageContaining("brainid.oauth2.token-name must match");
    }

    @Test
    void acceptsTokenNameWithDotsAndDashes() {
        OAuth2ProtocolProperties properties = new OAuth2ProtocolProperties(
                "https://sso.example.com", null, null, "brainid.session-token", false, null);

        assertThat(properties.tokenName()).isEqualTo("brainid.session-token");
    }
}