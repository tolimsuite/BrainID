package cn.tolim.brainid.oapi.sdk.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

import cn.tolim.brainid.oapi.sdk.error.ConfigError;

class ConfigTest {
    private static Config.Builder validBuilder() {
        return Config.builder()
                .authBaseUrl("https://auth.example.com")
                .appCode("demo-app")
                .clientId("demo-client")
                .clientSecret("demo-secret")
                .redirectUri("https://app.example.com/auth/callback")
                .postLogoutRedirectUri("https://app.example.com/");
    }

    @Test
    void requiredFieldsMustBePresentAndNonBlank() {
        List<Consumer<Config.Builder>> breakers = List.of(
                b -> b.authBaseUrl(null),
                b -> b.authBaseUrl("   "),
                b -> b.appCode(null),
                b -> b.appCode(""),
                b -> b.clientId(null),
                b -> b.clientId(" "),
                b -> b.clientSecret(null),
                b -> b.clientSecret(""),
                b -> b.redirectUri(null),
                b -> b.redirectUri(" "),
                b -> b.postLogoutRedirectUri(null),
                b -> b.postLogoutRedirectUri(""));
        for (Consumer<Config.Builder> breaker : breakers) {
            Config.Builder builder = validBuilder();
            breaker.accept(builder);
            assertThrows(ConfigError.class, builder::build);
        }
    }

    @Test
    void invalidUrlsFailConstruction() {
        List<Consumer<Config.Builder>> breakers = List.of(
                b -> b.authBaseUrl("ftp://auth.example.com"),
                b -> b.authBaseUrl("not a url"),
                b -> b.authBaseUrl("https://"),
                b -> b.authInternalBaseUrl("ftp://internal.example.com"),
                b -> b.redirectUri("not-a-url"),
                b -> b.redirectUri("ftp://app.example.com/callback"),
                b -> b.postLogoutRedirectUri("/relative"),
                b -> b.logoutJwksUri("ftp://auth.example.com/jwks"),
                b -> b.openapiBaseUrl("not-a-url"),
                b -> b.rabbitmqUrl("http://rabbit.example.com"));
        for (Consumer<Config.Builder> breaker : breakers) {
            Config.Builder builder = validBuilder();
            breaker.accept(builder);
            assertThrows(ConfigError.class, builder::build);
        }
    }

    @Test
    void defaultsAndDerivedUrls() {
        Config config = Config.of(
                "https://auth.example.com///",
                "demo-app",
                "demo-client",
                "demo-secret",
                "https://app.example.com/auth/callback",
                "https://app.example.com/");
        assertEquals("https://auth.example.com", config.getAuthBaseUrl());
        assertEquals("https://auth.example.com", config.getAuthInternalBaseUrl());
        assertEquals("https://auth.example.com/connect/demo-app", config.getIssuer());
        assertEquals("https://auth.example.com/connect/demo-app/authorize",
                config.getAuthorizationEndpoint());
        assertEquals("https://auth.example.com/connect/demo-app/token", config.getTokenEndpoint());
        assertEquals("https://auth.example.com/connect/demo-app/jwks", config.getAppJwksUri());
        assertEquals("https://auth.example.com/connect/demo-app/userinfo", config.getUserinfoEndpoint());
        assertEquals("https://auth.example.com/connect/demo-app/introspect", config.getIntrospectionEndpoint());
        assertEquals("https://auth.example.com/connect/demo-app/revoke", config.getRevocationEndpoint());
        assertEquals("https://auth.example.com/connect/logout", config.getEndSessionEndpoint());
        assertEquals("https://auth.example.com/connect/jwks", config.getLogoutJwksUri());
        assertFalse(config.hasExplicitLogoutJwksUri());
        assertEquals("https://auth.example.com/apis/brainid.tolim.cn/v1", config.getOpenApiBaseUrl());
        assertEquals(List.of("openid", "profile", "email", "phone"), config.getScopes());
        assertEquals("", config.getAppId());
        assertEquals("/auth/login", config.getLoginPath());
        assertEquals("/auth/callback", config.getCallbackPath());
        assertEquals("/logout", config.getLogoutPath());
        assertEquals("/logout/connect/back-channel/demo-app", config.getLogoutNotificationPath());
        assertEquals("/auth/session-check", config.getSessionCheckPath());
        assertEquals("brainid_session", config.getSessionCookieName());
        assertEquals(18000L, config.getSessionTtlSeconds());
        assertEquals(600L, config.getPendingLoginTtlSeconds());
        assertEquals(60L, config.getClockSkewSeconds());
        assertEquals(300L, config.getJwksCacheTtlSeconds());
        assertEquals(86400L, config.getRevocationTtlSeconds());
        assertEquals(10, config.getHttpTimeoutSeconds());
        assertTrue(config.isCookieSecure());
        assertFalse(config.isIntrospectionEnabled());
        assertEquals("", config.getRabbitmqUrl());
        assertEquals("brainid.events", config.getRabbitmqExchange());
        assertEquals("brainid.logout.notification", config.getRabbitmqRoutingKey());
        assertEquals("brainid.logout.demo-app", config.getRabbitmqQueue());
    }

    @Test
    void internalBaseAndCustomOverrides() {
        Config config = Config.builder()
                .authBaseUrl("http://auth.example.com/")
                .authInternalBaseUrl("http://auth-internal.example.com///")
                .appCode("orders")
                .clientId("orders-client")
                .clientSecret("orders-secret")
                .redirectUri("http://app.example.com/cb")
                .postLogoutRedirectUri("http://app.example.com/bye")
                .scopes(List.of("openid", "orders"))
                .appId("app-42")
                .loginPath("login")
                .callbackPath("/custom/cb")
                .logoutPath("signout")
                .logoutNotificationPath("/hooks/logout/{app_code}")
                .sessionCheckPath("/check")
                .sessionCookieName("sid_cookie")
                .sessionTtlSeconds(100)
                .pendingLoginTtlSeconds(50)
                .clockSkewSeconds(5)
                .jwksCacheTtlSeconds(20)
                .revocationTtlSeconds(30)
                .httpTimeoutSeconds(3)
                .cookieSecure(true)
                .introspectionEnabled(true)
                .logoutJwksUri("http://internal.example.com/custom-jwks")
                .openapiBaseUrl("http://api.example.com/v1/")
                .rabbitmqUrl("amqp://guest:guest@localhost:5672/%2f")
                .rabbitmqExchange("ex.custom")
                .rabbitmqRoutingKey("rk.custom")
                .rabbitmqQueue("q.custom.{app_code}")
                .build();
        assertEquals("http://auth.example.com", config.getAuthBaseUrl());
        assertEquals("http://auth-internal.example.com", config.getAuthInternalBaseUrl());
        assertEquals("http://auth.example.com/connect/orders/authorize", config.getAuthorizationEndpoint());
        assertEquals("http://auth-internal.example.com/connect/orders/token", config.getTokenEndpoint());
        assertEquals("http://auth-internal.example.com/connect/orders/jwks", config.getAppJwksUri());
        assertEquals("http://auth-internal.example.com/connect/orders/introspect",
                config.getIntrospectionEndpoint());
        assertEquals("http://auth.example.com/connect/logout", config.getEndSessionEndpoint());
        assertEquals("http://internal.example.com/custom-jwks", config.getLogoutJwksUri());
        assertTrue(config.hasExplicitLogoutJwksUri());
        assertEquals("http://api.example.com/v1", config.getOpenApiBaseUrl());
        assertEquals(List.of("openid", "orders"), config.getScopes());
        assertEquals("app-42", config.getAppId());
        assertEquals("/login", config.getLoginPath());
        assertEquals("/custom/cb", config.getCallbackPath());
        assertEquals("/signout", config.getLogoutPath());
        assertEquals("/hooks/logout/orders", config.getLogoutNotificationPath());
        assertEquals("/check", config.getSessionCheckPath());
        assertEquals("sid_cookie", config.getSessionCookieName());
        assertEquals(100L, config.getSessionTtlSeconds());
        assertEquals(50L, config.getPendingLoginTtlSeconds());
        assertEquals(5L, config.getClockSkewSeconds());
        assertEquals(20L, config.getJwksCacheTtlSeconds());
        assertEquals(30L, config.getRevocationTtlSeconds());
        assertEquals(3, config.getHttpTimeoutSeconds());
        assertTrue(config.isCookieSecure());
        assertTrue(config.isIntrospectionEnabled());
        assertEquals("amqp://guest:guest@localhost:5672/%2f", config.getRabbitmqUrl());
        assertEquals("ex.custom", config.getRabbitmqExchange());
        assertEquals("rk.custom", config.getRabbitmqRoutingKey());
        assertEquals("q.custom.orders", config.getRabbitmqQueue());
    }

    @Test
    void cookieSecureDerivedFromHttpAuthBaseAndCanBeOverridden() {
        Config http = Config.builder()
                .authBaseUrl("http://localhost:1990")
                .appCode("a")
                .clientId("c")
                .clientSecret("s")
                .redirectUri("http://localhost:3000/cb")
                .postLogoutRedirectUri("http://localhost:3000/")
                .build();
        assertFalse(http.isCookieSecure());
        Config forced = Config.builder()
                .authBaseUrl("http://localhost:1990")
                .appCode("a")
                .clientId("c")
                .clientSecret("s")
                .redirectUri("http://localhost:3000/cb")
                .postLogoutRedirectUri("http://localhost:3000/")
                .cookieSecure(true)
                .build();
        assertTrue(forced.isCookieSecure());
        Config disabled = Config.builder()
                .authBaseUrl("https://auth.example.com")
                .appCode("a")
                .clientId("c")
                .clientSecret("s")
                .redirectUri("https://app.example.com/cb")
                .postLogoutRedirectUri("https://app.example.com/")
                .cookieSecure(false)
                .build();
        assertFalse(disabled.isCookieSecure());
    }

    @Test
    void fromMapSupportsSnakeCaseAndCamelCase() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("auth_base_url", "https://auth.example.com");
        map.put("authInternalBaseUrl", "https://internal.example.com");
        map.put("app_code", "demo-app");
        map.put("client_id", "demo-client");
        map.put("client_secret", "demo-secret");
        map.put("redirect_uri", "https://app.example.com/cb");
        map.put("post_logout_redirect_uri", "https://app.example.com/");
        map.put("scopes", "openid email");
        map.put("session_ttl_seconds", "120");
        map.put("http_timeout_seconds", 5);
        map.put("cookie_secure", "false");
        map.put("introspection_enabled", true);
        map.put("logout_notification_path", "/hook/{app_code}");
        Config config = Config.fromMap(map);
        assertEquals("https://internal.example.com", config.getAuthInternalBaseUrl());
        assertEquals(List.of("openid", "email"), config.getScopes());
        assertEquals(120L, config.getSessionTtlSeconds());
        assertEquals(5, config.getHttpTimeoutSeconds());
        assertFalse(config.isCookieSecure());
        assertTrue(config.isIntrospectionEnabled());
        assertEquals("/hook/demo-app", config.getLogoutNotificationPath());
    }
    @Test
    void protocolConfigurationDefaultsAndValidation() {
        Config oidc = validBuilder().build();
        assertEquals(ProtocolType.OIDC, oidc.getProtocol());
        assertEquals(oidc.getRedirectUri(), oidc.getCasServiceUrl());
        assertEquals(oidc.getRedirectUri(), oidc.getSamlSpEntityId());
        assertEquals(oidc.getRedirectUri(), oidc.getSamlAcsUrl());
        assertEquals("https://auth.example.com/connect/demo-app/saml", oidc.getSamlIdpEntityId());
        assertEquals("https://auth.example.com/connect/demo-app/saml/sso", oidc.getSamlIdpSsoUrl());
        assertEquals("https://auth.example.com/connect/demo-app/saml/metadata",
                oidc.getSamlIdpMetadataUrl());
        assertEquals(Config.DEFAULT_SAML_NAME_ID_FORMAT, oidc.getSamlNameIdFormat());
        assertTrue(oidc.isSamlRequireSignature());
        assertEquals("username", oidc.getFormUsernameField());
        assertEquals("password", oidc.getFormPasswordField());
        assertEquals("", oidc.getFormSubjectField());
        assertEquals("https://auth.example.com/connect/demo-app/login", oidc.getUnifiedLoginEndpoint());
        assertEquals("https://auth.example.com/connect/demo-app/jwt/sso", oidc.getJwtIssuer());

        assertEquals(ProtocolType.SAML, validBuilder().protocol("SaMl").build().getProtocol());
        assertEquals(ProtocolType.CAS, validBuilder().protocol("cas").build().getProtocol());
        assertEquals(ProtocolType.FORM, validBuilder().protocol("FORM").build().getProtocol());
        assertThrows(ConfigError.class, () -> validBuilder().protocol("ldap").build());
        assertThrows(ConfigError.class, () -> validBuilder().protocol("jwt").build());

        Config custom = validBuilder()
                .protocol("saml")
                .casServiceUrl("https://cas.example.com/service")
                .samlSpEntityId("https://sp.example.com/entity")
                .samlAcsUrl("https://sp.example.com/acs")
                .samlIdpEntityId("https://idp.example.com/entity")
                .samlIdpSsoUrl("https://idp.example.com/sso")
                .samlIdpMetadataUrl("https://idp.example.com/metadata")
                .samlIdpCertificate("CERT")
                .samlSpPrivateKey("PRIVATE")
                .samlSpEncryptionPrivateKey("ENC")
                .samlNameIdFormat("urn:custom")
                .samlRequireSignature(false)
                .formUsernameField("user")
                .formPasswordField("pass")
                .formSubjectField("uid")
                .build();
        assertEquals("https://cas.example.com/service", custom.getCasServiceUrl());
        assertEquals("https://sp.example.com/entity", custom.getSamlSpEntityId());
        assertEquals("https://sp.example.com/acs", custom.getSamlAcsUrl());
        assertEquals("https://idp.example.com/entity", custom.getSamlIdpEntityId());
        assertEquals("https://idp.example.com/sso", custom.getSamlIdpSsoUrl());
        assertEquals("https://idp.example.com/metadata", custom.getSamlIdpMetadataUrl());
        assertEquals("CERT", custom.getSamlIdpCertificate());
        assertEquals("PRIVATE", custom.getSamlSpPrivateKey());
        assertEquals("ENC", custom.getSamlSpEncryptionPrivateKey());
        assertEquals("urn:custom", custom.getSamlNameIdFormat());
        assertFalse(custom.isSamlRequireSignature());
        assertEquals("user", custom.getFormUsernameField());
        assertEquals("pass", custom.getFormPasswordField());
        assertEquals("uid", custom.getFormSubjectField());

        Map<String, Object> map = new LinkedHashMap<>();
        map.put("auth_base_url", "https://auth.example.com");
        map.put("app_code", "demo-app");
        map.put("client_id", "demo-client");
        map.put("client_secret", "demo-secret");
        map.put("redirect_uri", "https://app.example.com/auth/callback");
        map.put("post_logout_redirect_uri", "https://app.example.com/");
        map.put("protocol", "form");
        map.put("form_username_field", "login");
        map.put("form_password_field", "secret");
        map.put("form_subject_field", "account_id");
        Config parsed = Config.fromMap(map);
        assertEquals(ProtocolType.FORM, parsed.getProtocol());
        assertEquals("login", parsed.getFormUsernameField());
        assertEquals("secret", parsed.getFormPasswordField());
        assertEquals("account_id", parsed.getFormSubjectField());
    }

}
