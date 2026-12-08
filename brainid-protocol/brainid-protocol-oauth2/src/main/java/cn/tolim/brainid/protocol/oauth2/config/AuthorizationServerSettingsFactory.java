package cn.tolim.brainid.protocol.oauth2.config;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import org.springframework.security.oauth2.server.authorization.settings.AuthorizationServerSettings;

public final class AuthorizationServerSettingsFactory {

    public static final String AUTHORIZATION_ENDPOINT = ApiVersion.path("oauth2/authorize");
    public static final String DEVICE_AUTHORIZATION_ENDPOINT = ApiVersion.path("oauth2/device_authorization");
    public static final String DEVICE_VERIFICATION_ENDPOINT = ApiVersion.path("oauth2/device_verification");
    public static final String TOKEN_ENDPOINT = ApiVersion.path("oauth2/token");
    public static final String JWK_SET_ENDPOINT = ApiVersion.path("oauth2/jwks");
    public static final String TOKEN_REVOCATION_ENDPOINT = ApiVersion.path("oauth2/revoke");
    public static final String TOKEN_INTROSPECTION_ENDPOINT = ApiVersion.path("oauth2/introspect");
    public static final String PUSHED_AUTHORIZATION_REQUEST_ENDPOINT = ApiVersion.path("oauth2/par");
    public static final String CLIENT_REGISTRATION_ENDPOINT = ApiVersion.path("oauth2/register");
    public static final String OIDC_CLIENT_REGISTRATION_ENDPOINT = ApiVersion.path("oidc/register");
    public static final String OIDC_USER_INFO_ENDPOINT = ApiVersion.path("oidc/userinfo");
    public static final String OIDC_LOGOUT_ENDPOINT = ApiVersion.path("oidc/logout");

    public static AuthorizationServerSettings create(OAuth2ProtocolProperties properties) {
        return AuthorizationServerSettings.builder()
                .issuer(properties.issuer())
                .multipleIssuersAllowed(false)
                .authorizationEndpoint(AUTHORIZATION_ENDPOINT)
                .pushedAuthorizationRequestEndpoint(PUSHED_AUTHORIZATION_REQUEST_ENDPOINT)
                .deviceAuthorizationEndpoint(DEVICE_AUTHORIZATION_ENDPOINT)
                .deviceVerificationEndpoint(DEVICE_VERIFICATION_ENDPOINT)
                .tokenEndpoint(TOKEN_ENDPOINT)
                .jwkSetEndpoint(JWK_SET_ENDPOINT)
                .tokenRevocationEndpoint(TOKEN_REVOCATION_ENDPOINT)
                .tokenIntrospectionEndpoint(TOKEN_INTROSPECTION_ENDPOINT)
                .clientRegistrationEndpoint(CLIENT_REGISTRATION_ENDPOINT)
                .oidcClientRegistrationEndpoint(OIDC_CLIENT_REGISTRATION_ENDPOINT)
                .oidcUserInfoEndpoint(OIDC_USER_INFO_ENDPOINT)
                .oidcLogoutEndpoint(OIDC_LOGOUT_ENDPOINT)
                .build();
    }

    private AuthorizationServerSettingsFactory() {
    }
}