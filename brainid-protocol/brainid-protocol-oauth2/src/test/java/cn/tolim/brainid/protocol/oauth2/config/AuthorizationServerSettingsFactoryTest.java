package cn.tolim.brainid.protocol.oauth2.config;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.server.authorization.settings.AuthorizationServerSettings;

class AuthorizationServerSettingsFactoryTest {

    private static final OAuth2ProtocolProperties PROPERTIES = new OAuth2ProtocolProperties(
            "https://sso.example.com", "brainid-oauth2", "/login", null, false, null);

    @Test
    void exposesEveryEndpointUnderTheVersionedPrefix() {
        AuthorizationServerSettings settings = AuthorizationServerSettingsFactory.create(PROPERTIES);

        assertThat(settings.getIssuer()).isEqualTo("https://sso.example.com");
        assertThat(settings.isMultipleIssuersAllowed()).isFalse();
        assertThat(settings.getAuthorizationEndpoint()).isEqualTo(ApiVersion.path("oauth2/authorize"));
        assertThat(settings.getTokenEndpoint()).isEqualTo(ApiVersion.path("oauth2/token"));
        assertThat(settings.getJwkSetEndpoint()).isEqualTo(ApiVersion.path("oauth2/jwks"));
        assertThat(settings.getTokenRevocationEndpoint()).isEqualTo(ApiVersion.path("oauth2/revoke"));
        assertThat(settings.getTokenIntrospectionEndpoint()).isEqualTo(ApiVersion.path("oauth2/introspect"));
        assertThat(settings.getDeviceAuthorizationEndpoint())
                .isEqualTo(ApiVersion.path("oauth2/device_authorization"));
        assertThat(settings.getDeviceVerificationEndpoint())
                .isEqualTo(ApiVersion.path("oauth2/device_verification"));
        assertThat(settings.getPushedAuthorizationRequestEndpoint()).isEqualTo(ApiVersion.path("oauth2/par"));
        assertThat(settings.getClientRegistrationEndpoint()).isEqualTo(ApiVersion.path("oauth2/register"));
        assertThat(settings.getOidcClientRegistrationEndpoint()).isEqualTo(ApiVersion.path("oidc/register"));
        assertThat(settings.getOidcUserInfoEndpoint()).isEqualTo(ApiVersion.path("oidc/userinfo"));
        assertThat(settings.getOidcLogoutEndpoint()).isEqualTo(ApiVersion.path("oidc/logout"));
    }

    @Test
    void keepsEveryEndpointInsideTheApiPrefix() {
        AuthorizationServerSettings settings = AuthorizationServerSettingsFactory.create(PROPERTIES);

        assertThat(ApiVersion.isApiPath(settings.getAuthorizationEndpoint())).isTrue();
        assertThat(ApiVersion.isApiPath(settings.getTokenEndpoint())).isTrue();
        assertThat(ApiVersion.isApiPath(settings.getJwkSetEndpoint())).isTrue();
        assertThat(ApiVersion.isApiPath(settings.getOidcUserInfoEndpoint())).isTrue();
        assertThat(ApiVersion.isApiPath(settings.getOidcLogoutEndpoint())).isTrue();
    }
}