package cn.tolim.brainid.oapi.sdk.config;

import cn.tolim.brainid.oapi.sdk.crypto.PemSupport;
import cn.tolim.brainid.oapi.sdk.error.ConfigError;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Immutable BrainID SDK configuration with derived endpoint URLs and validation. */
public final class Config {
    public static final List<String> DEFAULT_SCOPES =
            Collections.unmodifiableList(Arrays.asList("openid", "profile", "email", "phone"));
    public static final String DEFAULT_SAML_NAME_ID_FORMAT =
            "urn:oasis:names:tc:SAML:1.1:nameid-format:unspecified";

    private final String authBaseUrl;
    private final String authInternalBaseUrl;
    private final String appCode;
    private final String clientId;
    private final String clientSecret;
    private final String redirectUri;
    private final String postLogoutRedirectUri;
    private final List<String> scopes;
    private final String appId;
    private final ProtocolType protocol;
    private final String casServiceUrl;
    private final String samlSpEntityId;
    private final String samlAcsUrl;
    private final String samlIdpEntityId;
    private final String samlIdpSsoUrl;
    private final String samlIdpMetadataUrl;
    private final String samlIdpCertificate;
    private final String samlSpPrivateKey;
    private final String samlSpEncryptionPrivateKey;
    private final String samlNameIdFormat;
    private final boolean samlRequireSignature;
    private final boolean samlAllowUnsolicited;
    private final String jwtPublicKey;
    private final boolean jwtAllowUnsolicited;
    private final String formUsernameField;
    private final String formPasswordField;
    private final String formSubjectField;
    private final String loginPath;
    private final String callbackPath;
    private final String logoutPath;
    private final String logoutNotificationPath;
    private final String sessionCheckPath;
    private final String sessionCookieName;
    private final String loginStateCookieName;
    private final long sessionTtlSeconds;
    private final long pendingLoginTtlSeconds;
    private final long clockSkewSeconds;
    private final long jwksCacheTtlSeconds;
    private final long revocationTtlSeconds;
    private final int httpTimeoutSeconds;
    private final boolean cookieSecure;
    private final boolean introspectionEnabled;
    private final String logoutJwksUri;
    private final String openApiBaseUrl;
    private final String rabbitmqUrl;
    private final String rabbitmqExchange;
    private final String rabbitmqRoutingKey;
    private final String rabbitmqQueue;

    private Config(Builder builder) {
        this.authBaseUrl = stripTrailingSlash(requireNonBlank(builder.authBaseUrl, "auth_base_url"));
        validateHttpUrl(this.authBaseUrl, "auth_base_url");
        String internal = builder.authInternalBaseUrl;
        if (internal == null || internal.trim().isEmpty()) {
            this.authInternalBaseUrl = this.authBaseUrl;
        } else {
            String normalized = stripTrailingSlash(internal.trim());
            validateHttpUrl(normalized, "auth_internal_base_url");
            this.authInternalBaseUrl = normalized;
        }
        this.appCode = requireNonBlank(builder.appCode, "app_code").trim();
        this.clientId = requireNonBlank(builder.clientId, "client_id").trim();
        this.clientSecret = requireNonBlank(builder.clientSecret, "client_secret");
        this.redirectUri = requireNonBlank(builder.redirectUri, "redirect_uri").trim();
        validateHttpUrl(this.redirectUri, "redirect_uri");
        this.postLogoutRedirectUri = requireNonBlank(builder.postLogoutRedirectUri, "post_logout_redirect_uri").trim();
        validateHttpUrl(this.postLogoutRedirectUri, "post_logout_redirect_uri");
        this.scopes = Collections.unmodifiableList(new ArrayList<>(
                builder.scopes == null ? DEFAULT_SCOPES : builder.scopes));
        this.appId = builder.appId == null ? "" : builder.appId.trim();
        this.protocol = builder.protocol == null ? ProtocolType.OIDC : builder.protocol;

        this.casServiceUrl = optionalUrl(builder.casServiceUrl, "cas_service_url");
        this.samlSpEntityId = normalizeOptional(builder.samlSpEntityId, "");
        this.samlAcsUrl = optionalUrl(builder.samlAcsUrl, "saml_acs_url");
        this.samlIdpEntityId = normalizeOptional(builder.samlIdpEntityId, "");
        this.samlIdpSsoUrl = optionalUrl(builder.samlIdpSsoUrl, "saml_idp_sso_url");
        this.samlIdpMetadataUrl = optionalUrl(builder.samlIdpMetadataUrl, "saml_idp_metadata_url");
        this.samlIdpCertificate = builder.samlIdpCertificate == null ? "" : builder.samlIdpCertificate.trim();
        this.samlSpPrivateKey = builder.samlSpPrivateKey == null ? "" : builder.samlSpPrivateKey.trim();
        this.samlSpEncryptionPrivateKey = builder.samlSpEncryptionPrivateKey == null
                ? "" : builder.samlSpEncryptionPrivateKey.trim();
        this.samlNameIdFormat = normalizeOptional(builder.samlNameIdFormat, DEFAULT_SAML_NAME_ID_FORMAT);
        this.samlRequireSignature = builder.samlRequireSignature;
        this.samlAllowUnsolicited = builder.samlAllowUnsolicited;
        this.jwtPublicKey = builder.jwtPublicKey == null ? "" : builder.jwtPublicKey.trim();
        if (this.protocol == ProtocolType.JWT) {
            if (this.jwtPublicKey.isEmpty()) {
                throw new ConfigError("missing required config: jwt_public_key");
            }
            try {
                PemSupport.parseRsaPublicKey(this.jwtPublicKey);
            } catch (RuntimeException e) {
                throw new ConfigError("invalid jwt_public_key");
            }
        }
        this.jwtAllowUnsolicited = builder.jwtAllowUnsolicited;
        this.formUsernameField = normalizeOptional(builder.formUsernameField, "username");
        this.formPasswordField = normalizeOptional(builder.formPasswordField, "password");
        this.formSubjectField = normalizeOptional(builder.formSubjectField, "");

        this.loginPath = normalizePath(builder.loginPath, "/auth/login");
        this.callbackPath = normalizePath(builder.callbackPath, "/auth/callback");
        this.logoutPath = normalizePath(builder.logoutPath, "/logout");
        String notificationPath = builder.logoutNotificationPath;
        if (notificationPath == null || notificationPath.trim().isEmpty()) {
            notificationPath = "/logout/connect/back-channel/" + this.appCode;
        } else {
            notificationPath = notificationPath.trim();
            notificationPath = notificationPath.replace("{app_code}", this.appCode).replace("{appCode}", this.appCode);
            if (!notificationPath.startsWith("/")) {
                notificationPath = "/" + notificationPath;
            }
        }
        this.logoutNotificationPath = notificationPath;
        this.sessionCheckPath = normalizePath(builder.sessionCheckPath, "/auth/session-check");
        this.sessionCookieName = normalizeOptional(builder.sessionCookieName, "brainid_session");
        this.loginStateCookieName = normalizeOptional(
                builder.loginStateCookieName, "brainid_login_state");
        this.sessionTtlSeconds = builder.sessionTtlSeconds;
        this.pendingLoginTtlSeconds = builder.pendingLoginTtlSeconds;
        this.clockSkewSeconds = builder.clockSkewSeconds;
        this.jwksCacheTtlSeconds = builder.jwksCacheTtlSeconds;
        this.revocationTtlSeconds = builder.revocationTtlSeconds;
        this.httpTimeoutSeconds = builder.httpTimeoutSeconds;
        this.cookieSecure = builder.cookieSecure != null
                ? builder.cookieSecure
                : this.authBaseUrl.toLowerCase(Locale.ROOT).startsWith("https://");
        this.introspectionEnabled = builder.introspectionEnabled;
        String explicitLogoutJwks = builder.logoutJwksUri == null ? "" : builder.logoutJwksUri.trim();
        if (!explicitLogoutJwks.isEmpty()) {
            validateHttpUrl(explicitLogoutJwks, "logout_jwks_uri");
        }
        this.logoutJwksUri = explicitLogoutJwks;
        String openapi = builder.openapiBaseUrl;
        if (openapi == null || openapi.trim().isEmpty()) {
            this.openApiBaseUrl = this.authBaseUrl + "/apis/brainid.tolim.cn/v1";
        } else {
            String normalized = stripTrailingSlash(openapi.trim());
            validateHttpUrl(normalized, "openapi_base_url");
            this.openApiBaseUrl = normalized;
        }
        String rabbitUrl = builder.rabbitmqUrl == null ? "" : builder.rabbitmqUrl.trim();
        if (!rabbitUrl.isEmpty()) {
            validateAmqpUrl(rabbitUrl);
        }
        this.rabbitmqUrl = rabbitUrl;
        this.rabbitmqExchange = normalizeOptional(builder.rabbitmqExchange, "brainid.events");
        this.rabbitmqRoutingKey = normalizeOptional(builder.rabbitmqRoutingKey, "brainid.logout.notification");
        String queue = builder.rabbitmqQueue;
        if (queue == null || queue.trim().isEmpty()) {
            queue = "brainid.logout." + this.appCode;
        } else {
            queue = queue.trim().replace("{app_code}", this.appCode).replace("{appCode}", this.appCode);
        }
        this.rabbitmqQueue = queue;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static Config of(
            String authBaseUrl,
            String appCode,
            String clientId,
            String clientSecret,
            String redirectUri,
            String postLogoutRedirectUri) {
        return builder()
                .authBaseUrl(authBaseUrl)
                .appCode(appCode)
                .clientId(clientId)
                .clientSecret(clientSecret)
                .redirectUri(redirectUri)
                .postLogoutRedirectUri(postLogoutRedirectUri)
                .build();
    }

    public static Config fromMap(Map<String, ?> values) {
        Builder builder = builder();
        if (values == null) {
            return builder.build();
        }
        setString(values, builder, "auth_base_url", "authBaseUrl", builder::authBaseUrl);
        setString(values, builder, "auth_internal_base_url", "authInternalBaseUrl", builder::authInternalBaseUrl);
        setString(values, builder, "app_code", "appCode", builder::appCode);
        setString(values, builder, "client_id", "clientId", builder::clientId);
        setString(values, builder, "client_secret", "clientSecret", builder::clientSecret);
        setString(values, builder, "redirect_uri", "redirectUri", builder::redirectUri);
        setString(values, builder, "post_logout_redirect_uri", "postLogoutRedirectUri", builder::postLogoutRedirectUri);
        Object scopesValue = lookup(values, "scopes");
        if (scopesValue instanceof Collection<?> collection) {
            List<String> scopes = new ArrayList<>();
            for (Object item : collection) {
                if (item != null) {
                    scopes.add(String.valueOf(item));
                }
            }
            builder.scopes(scopes);
        } else if (scopesValue instanceof String string && !string.trim().isEmpty()) {
            builder.scopes(Arrays.asList(string.trim().split("[,\\s]+")));
        }
        setString(values, builder, "app_id", "appId", builder::appId);
        setString(values, builder, "protocol", "protocol", builder::protocol);
        setString(values, builder, "cas_service_url", "casServiceUrl", builder::casServiceUrl);
        setString(values, builder, "saml_sp_entity_id", "samlSpEntityId", builder::samlSpEntityId);
        setString(values, builder, "saml_acs_url", "samlAcsUrl", builder::samlAcsUrl);
        setString(values, builder, "saml_idp_entity_id", "samlIdpEntityId", builder::samlIdpEntityId);
        setString(values, builder, "saml_idp_sso_url", "samlIdpSsoUrl", builder::samlIdpSsoUrl);
        setString(values, builder, "saml_idp_metadata_url", "samlIdpMetadataUrl", builder::samlIdpMetadataUrl);
        setString(values, builder, "saml_idp_certificate", "samlIdpCertificate", builder::samlIdpCertificate);
        setString(values, builder, "saml_sp_private_key", "samlSpPrivateKey", builder::samlSpPrivateKey);
        setString(values, builder, "saml_sp_encryption_private_key", "samlSpEncryptionPrivateKey",
                builder::samlSpEncryptionPrivateKey);
        setString(values, builder, "saml_name_id_format", "samlNameIdFormat", builder::samlNameIdFormat);
        Boolean requireSig = firstBoolean(values, "saml_require_signature", "samlRequireSignature");
        if (requireSig != null) {
            builder.samlRequireSignature(requireSig);
        }
        Boolean allowUnsolicitedSaml = firstBoolean(
                values, "saml_allow_unsolicited", "samlAllowUnsolicited");
        if (allowUnsolicitedSaml != null) {
            builder.samlAllowUnsolicited(allowUnsolicitedSaml);
        }
        setString(values, builder, "jwt_public_key", "jwtPublicKey", builder::jwtPublicKey);
        Boolean allowUnsolicitedJwt = firstBoolean(
                values, "jwt_allow_unsolicited", "jwtAllowUnsolicited");
        if (allowUnsolicitedJwt != null) {
            builder.jwtAllowUnsolicited(allowUnsolicitedJwt);
        }
        setString(values, builder, "form_username_field", "formUsernameField", builder::formUsernameField);
        setString(values, builder, "form_password_field", "formPasswordField", builder::formPasswordField);
        setString(values, builder, "form_subject_field", "formSubjectField", builder::formSubjectField);
        setString(values, builder, "login_path", "loginPath", builder::loginPath);
        setString(values, builder, "callback_path", "callbackPath", builder::callbackPath);
        setString(values, builder, "logout_path", "logoutPath", builder::logoutPath);
        setString(values, builder, "logout_notification_path", "logoutNotificationPath", builder::logoutNotificationPath);
        setString(values, builder, "session_check_path", "sessionCheckPath", builder::sessionCheckPath);
        setString(values, builder, "session_cookie_name", "sessionCookieName", builder::sessionCookieName);
        setString(values, builder, "login_state_cookie_name", "loginStateCookieName",
                builder::loginStateCookieName);
        setLong(values, builder, "session_ttl_seconds", "sessionTtlSeconds", builder::sessionTtlSeconds);
        setLong(values, builder, "pending_login_ttl_seconds", "pendingLoginTtlSeconds", builder::pendingLoginTtlSeconds);
        setLong(values, builder, "clock_skew_seconds", "clockSkewSeconds", builder::clockSkewSeconds);
        setLong(values, builder, "jwks_cache_ttl_seconds", "jwksCacheTtlSeconds", builder::jwksCacheTtlSeconds);
        setLong(values, builder, "revocation_ttl_seconds", "revocationTtlSeconds", builder::revocationTtlSeconds);
        Long timeout = firstLong(values, "http_timeout_seconds", "httpTimeoutSeconds");
        if (timeout != null) {
            builder.httpTimeoutSeconds(timeout.intValue());
        }
        Boolean secure = firstBoolean(values, "cookie_secure", "cookieSecure");
        if (secure != null) {
            builder.cookieSecure(secure);
        }
        Boolean introspection = firstBoolean(values, "introspection_enabled", "introspectionEnabled");
        if (introspection != null) {
            builder.introspectionEnabled(introspection);
        }
        setString(values, builder, "logout_jwks_uri", "logoutJwksUri", builder::logoutJwksUri);
        setString(values, builder, "openapi_base_url", "openApiBaseUrl", builder::openapiBaseUrl);
        if (lookup(values, "openapi_base_url") == null && lookup(values, "openApiBaseUrl") == null
                && lookup(values, "openapiBaseUrl") != null) {
            builder.openapiBaseUrl(String.valueOf(lookup(values, "openapiBaseUrl")));
        }
        setString(values, builder, "rabbitmq_url", "rabbitmqUrl", builder::rabbitmqUrl);
        setString(values, builder, "rabbitmq_exchange", "rabbitmqExchange", builder::rabbitmqExchange);
        setString(values, builder, "rabbitmq_routing_key", "rabbitmqRoutingKey", builder::rabbitmqRoutingKey);
        setString(values, builder, "rabbitmq_queue", "rabbitmqQueue", builder::rabbitmqQueue);
        return builder.build();
    }

    private static Object lookup(Map<String, ?> values, String key) {
        if (values.containsKey(key)) {
            return values.get(key);
        }
        return null;
    }

    private static void setString(Map<String, ?> values, Builder builder, String snake, String camel,
                                  java.util.function.Consumer<String> setter) {
        Object value = lookup(values, snake);
        if (value == null) {
            value = lookup(values, camel);
        }
        if (value != null) {
            setter.accept(String.valueOf(value));
        }
    }

    private static void setLong(Map<String, ?> values, Builder builder, String snake, String camel,
                                java.util.function.LongConsumer setter) {
        Long value = firstLong(values, snake, camel);
        if (value != null) {
            setter.accept(value);
        }
    }

    private static Long firstLong(Map<String, ?> values, String... keys) {
        for (String key : keys) {
            Object value = lookup(values, key);
            if (value instanceof Number number) {
                return number.longValue();
            }
            if (value instanceof String string && !string.trim().isEmpty()) {
                try {
                    return Long.parseLong(string.trim());
                } catch (NumberFormatException e) {
                    throw new ConfigError("invalid numeric value for " + key);
                }
            }
        }
        return null;
    }

    private static Boolean firstBoolean(Map<String, ?> values, String... keys) {
        for (String key : keys) {
            Object value = lookup(values, key);
            if (value instanceof Boolean bool) {
                return bool;
            }
            if (value instanceof String string && !string.trim().isEmpty()) {
                String normalized = string.trim().toLowerCase(Locale.ROOT);
                if (normalized.equals("true") || normalized.equals("1") || normalized.equals("yes")) {
                    return true;
                }
                if (normalized.equals("false") || normalized.equals("0") || normalized.equals("no")) {
                    return false;
                }
                throw new ConfigError("invalid boolean value for " + key);
            }
        }
        return null;
    }

    private static String requireNonBlank(String value, String field) {
        if (value == null || value.trim().isEmpty()) {
            throw new ConfigError("missing required config: " + field);
        }
        return value;
    }

    private static String stripTrailingSlash(String value) {
        String result = value.trim();
        while (result.endsWith("/")) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }

    private static String normalizePath(String value, String fallback) {
        if (value == null || value.trim().isEmpty()) {
            return fallback;
        }
        String path = value.trim();
        if (!path.startsWith("/")) {
            path = "/" + path;
        }
        return path;
    }

    private static String normalizeOptional(String value, String fallback) {
        if (value == null || value.trim().isEmpty()) {
            return fallback;
        }
        return value.trim();
    }

    private static String optionalUrl(String value, String field) {
        if (value == null || value.trim().isEmpty()) {
            return "";
        }
        String normalized = value.trim();
        validateHttpUrl(normalized, field);
        return normalized;
    }

    private static void validateHttpUrl(String value, String field) {
        URI uri;
        try {
            uri = new URI(value);
        } catch (URISyntaxException e) {
            throw new ConfigError("invalid URL for " + field);
        }
        String scheme = uri.getScheme();
        if (!uri.isAbsolute() || scheme == null
                || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))) {
            throw new ConfigError("invalid URL scheme for " + field + ": expected http or https");
        }
        if (uri.getHost() == null || uri.getHost().isEmpty()) {
            throw new ConfigError("invalid URL host for " + field);
        }
    }

    private static void validateAmqpUrl(String value) {
        URI uri;
        try {
            uri = new URI(value);
        } catch (URISyntaxException e) {
            throw new ConfigError("invalid URL for rabbitmq_url");
        }
        String scheme = uri.getScheme();
        if (!uri.isAbsolute() || scheme == null
                || (!scheme.equalsIgnoreCase("amqp") && !scheme.equalsIgnoreCase("amqps"))) {
            throw new ConfigError("invalid URL scheme for rabbitmq_url: expected amqp or amqps");
        }
    }

    public String getAuthBaseUrl() {
        return authBaseUrl;
    }

    public String getAuthInternalBaseUrl() {
        return authInternalBaseUrl;
    }

    public String getAppCode() {
        return appCode;
    }

    public String getClientId() {
        return clientId;
    }

    public String getClientSecret() {
        return clientSecret;
    }

    public String getRedirectUri() {
        return redirectUri;
    }

    public String getPostLogoutRedirectUri() {
        return postLogoutRedirectUri;
    }

    public List<String> getScopes() {
        return scopes;
    }

    public String getAppId() {
        return appId;
    }

    public ProtocolType getProtocol() {
        return protocol;
    }

    public String getCasServiceUrl() {
        return casServiceUrl.isEmpty() ? redirectUri : casServiceUrl;
    }

    public String getSamlSpEntityId() {
        return samlSpEntityId.isEmpty() ? redirectUri : samlSpEntityId;
    }

    public String getSamlAcsUrl() {
        return samlAcsUrl.isEmpty() ? redirectUri : samlAcsUrl;
    }

    public String getSamlIdpEntityId() {
        return samlIdpEntityId.isEmpty() ? authBaseUrl + "/connect/" + appCode + "/saml" : samlIdpEntityId;
    }

    public String getSamlIdpSsoUrl() {
        return samlIdpSsoUrl.isEmpty() ? authBaseUrl + "/connect/" + appCode + "/saml/sso" : samlIdpSsoUrl;
    }

    public String getSamlIdpMetadataUrl() {
        return samlIdpMetadataUrl.isEmpty()
                ? authInternalBaseUrl + "/connect/" + appCode + "/saml/metadata" : samlIdpMetadataUrl;
    }

    public String getSamlIdpCertificate() {
        return samlIdpCertificate;
    }

    public String getSamlSpPrivateKey() {
        return samlSpPrivateKey;
    }

    public String getSamlSpEncryptionPrivateKey() {
        return samlSpEncryptionPrivateKey;
    }

    public String getSamlNameIdFormat() {
        return samlNameIdFormat;
    }

    public boolean isSamlRequireSignature() {
        return samlRequireSignature;
    }

    public boolean isSamlAllowUnsolicited() {
        return samlAllowUnsolicited;
    }

    public boolean getSamlAllowUnsolicited() {
        return samlAllowUnsolicited;
    }

    public boolean isJwtAllowUnsolicited() {
        return jwtAllowUnsolicited;
    }

    public boolean getJwtAllowUnsolicited() {
        return jwtAllowUnsolicited;
    }

    public String getLoginStateCookieName() {
        return loginStateCookieName;
    }

    public String getJwtPublicKey() {
        return jwtPublicKey;
    }

    public String getJwtIssuer() {
        return authBaseUrl + "/connect/" + appCode + "/jwt/sso";
    }

    public String getFormUsernameField() {
        return formUsernameField;
    }

    public String getFormPasswordField() {
        return formPasswordField;
    }

    public String getFormSubjectField() {
        return formSubjectField;
    }

    public String getUnifiedLoginEndpoint() {
        return authBaseUrl + "/connect/" + appCode + "/login";
    }

    public String getLoginPath() {
        return loginPath;
    }

    public String getCallbackPath() {
        return callbackPath;
    }

    public String getLogoutPath() {
        return logoutPath;
    }

    public String getLogoutNotificationPath() {
        return logoutNotificationPath;
    }

    public String getSessionCheckPath() {
        return sessionCheckPath;
    }

    public String getSessionCookieName() {
        return sessionCookieName;
    }

    public long getSessionTtlSeconds() {
        return sessionTtlSeconds;
    }

    public long getPendingLoginTtlSeconds() {
        return pendingLoginTtlSeconds;
    }

    public long getClockSkewSeconds() {
        return clockSkewSeconds;
    }

    public long getJwksCacheTtlSeconds() {
        return jwksCacheTtlSeconds;
    }

    public long getRevocationTtlSeconds() {
        return revocationTtlSeconds;
    }

    public int getHttpTimeoutSeconds() {
        return httpTimeoutSeconds;
    }

    public boolean isCookieSecure() {
        return cookieSecure;
    }

    public boolean getCookieSecure() {
        return cookieSecure;
    }

    public boolean isIntrospectionEnabled() {
        return introspectionEnabled;
    }

    public boolean getIntrospectionEnabled() {
        return introspectionEnabled;
    }

    public String getLogoutJwksUri() {
        return logoutJwksUri.isEmpty() ? authInternalBaseUrl + "/connect/jwks" : logoutJwksUri;
    }

    public boolean hasExplicitLogoutJwksUri() {
        return !logoutJwksUri.isEmpty();
    }

    public String getOpenApiBaseUrl() {
        return openApiBaseUrl;
    }

    public String getOpenapiBaseUrl() {
        return openApiBaseUrl;
    }

    public String getRabbitmqUrl() {
        return rabbitmqUrl;
    }

    public String getRabbitmqExchange() {
        return rabbitmqExchange;
    }

    public String getRabbitmqRoutingKey() {
        return rabbitmqRoutingKey;
    }

    public String getRabbitmqQueue() {
        return rabbitmqQueue;
    }

    public String getIssuer() {
        return authBaseUrl + "/connect/" + appCode;
    }

    public String getAuthorizationEndpoint() {
        return authBaseUrl + "/connect/" + appCode + "/authorize";
    }

    public String getTokenEndpoint() {
        return authInternalBaseUrl + "/connect/" + appCode + "/token";
    }

    public String getAppJwksUri() {
        return authInternalBaseUrl + "/connect/" + appCode + "/jwks";
    }

    public String getUserinfoEndpoint() {
        return authInternalBaseUrl + "/connect/" + appCode + "/userinfo";
    }

    public String getIntrospectionEndpoint() {
        return authInternalBaseUrl + "/connect/" + appCode + "/introspect";
    }

    public String getRevocationEndpoint() {
        return authInternalBaseUrl + "/connect/" + appCode + "/revoke";
    }

    public String getEndSessionEndpoint() {
        return authBaseUrl + "/connect/logout";
    }

    public static final class Builder {
        private String authBaseUrl;
        private String authInternalBaseUrl;
        private String appCode;
        private String clientId;
        private String clientSecret;
        private String redirectUri;
        private String postLogoutRedirectUri;
        private List<String> scopes = DEFAULT_SCOPES;
        private String appId = "";
        private ProtocolType protocol = ProtocolType.OIDC;
        private String casServiceUrl;
        private String samlSpEntityId;
        private String samlAcsUrl;
        private String samlIdpEntityId;
        private String samlIdpSsoUrl;
        private String samlIdpMetadataUrl;
        private String samlIdpCertificate;
        private String samlSpPrivateKey;
        private String samlSpEncryptionPrivateKey;
        private String samlNameIdFormat = DEFAULT_SAML_NAME_ID_FORMAT;
        private boolean samlRequireSignature = true;
        private boolean samlAllowUnsolicited = false;
        private String jwtPublicKey;
        private boolean jwtAllowUnsolicited = false;
        private String formUsernameField = "username";
        private String formPasswordField = "password";
        private String formSubjectField = "";
        private String loginPath = "/auth/login";
        private String callbackPath = "/auth/callback";
        private String logoutPath = "/logout";
        private String logoutNotificationPath;
        private String sessionCheckPath = "/auth/session-check";
        private String sessionCookieName = "brainid_session";
        private String loginStateCookieName = "brainid_login_state";
        private long sessionTtlSeconds = 18000L;
        private long pendingLoginTtlSeconds = 600L;
        private long clockSkewSeconds = 60L;
        private long jwksCacheTtlSeconds = 300L;
        private long revocationTtlSeconds = 86400L;
        private int httpTimeoutSeconds = 10;
        private Boolean cookieSecure;
        private boolean introspectionEnabled = false;
        private String logoutJwksUri;
        private String openapiBaseUrl;
        private String rabbitmqUrl;
        private String rabbitmqExchange = "brainid.events";
        private String rabbitmqRoutingKey = "brainid.logout.notification";
        private String rabbitmqQueue;

        private Builder() {
        }

        public Builder authBaseUrl(String authBaseUrl) {
            this.authBaseUrl = authBaseUrl;
            return this;
        }

        public Builder authInternalBaseUrl(String authInternalBaseUrl) {
            this.authInternalBaseUrl = authInternalBaseUrl;
            return this;
        }

        public Builder appCode(String appCode) {
            this.appCode = appCode;
            return this;
        }

        public Builder clientId(String clientId) {
            this.clientId = clientId;
            return this;
        }

        public Builder clientSecret(String clientSecret) {
            this.clientSecret = clientSecret;
            return this;
        }

        public Builder redirectUri(String redirectUri) {
            this.redirectUri = redirectUri;
            return this;
        }

        public Builder postLogoutRedirectUri(String postLogoutRedirectUri) {
            this.postLogoutRedirectUri = postLogoutRedirectUri;
            return this;
        }

        public Builder scopes(List<String> scopes) {
            this.scopes = scopes == null ? DEFAULT_SCOPES : new ArrayList<>(scopes);
            return this;
        }

        public Builder scopes(String... scopes) {
            this.scopes = scopes == null ? DEFAULT_SCOPES : Arrays.asList(scopes);
            return this;
        }

        public Builder appId(String appId) {
            this.appId = appId;
            return this;
        }

        public Builder protocol(ProtocolType protocol) {
            this.protocol = protocol == null ? ProtocolType.OIDC : protocol;
            return this;
        }

        public Builder protocol(String protocol) {
            this.protocol = ProtocolType.parse(protocol);
            return this;
        }

        public Builder casServiceUrl(String casServiceUrl) {
            this.casServiceUrl = casServiceUrl;
            return this;
        }

        public Builder samlSpEntityId(String samlSpEntityId) {
            this.samlSpEntityId = samlSpEntityId;
            return this;
        }

        public Builder samlAcsUrl(String samlAcsUrl) {
            this.samlAcsUrl = samlAcsUrl;
            return this;
        }

        public Builder samlIdpEntityId(String samlIdpEntityId) {
            this.samlIdpEntityId = samlIdpEntityId;
            return this;
        }

        public Builder samlIdpSsoUrl(String samlIdpSsoUrl) {
            this.samlIdpSsoUrl = samlIdpSsoUrl;
            return this;
        }

        public Builder samlIdpMetadataUrl(String samlIdpMetadataUrl) {
            this.samlIdpMetadataUrl = samlIdpMetadataUrl;
            return this;
        }

        public Builder samlIdpCertificate(String samlIdpCertificate) {
            this.samlIdpCertificate = samlIdpCertificate;
            return this;
        }

        public Builder samlSpPrivateKey(String samlSpPrivateKey) {
            this.samlSpPrivateKey = samlSpPrivateKey;
            return this;
        }

        public Builder samlSpEncryptionPrivateKey(String samlSpEncryptionPrivateKey) {
            this.samlSpEncryptionPrivateKey = samlSpEncryptionPrivateKey;
            return this;
        }

        public Builder samlNameIdFormat(String samlNameIdFormat) {
            this.samlNameIdFormat = samlNameIdFormat;
            return this;
        }

        public Builder samlRequireSignature(boolean samlRequireSignature) {
            this.samlRequireSignature = samlRequireSignature;
            return this;
        }

        public Builder samlAllowUnsolicited(boolean samlAllowUnsolicited) {
            this.samlAllowUnsolicited = samlAllowUnsolicited;
            return this;
        }

        public Builder jwtPublicKey(String jwtPublicKey) {
            this.jwtPublicKey = jwtPublicKey;
            return this;
        }

        public Builder jwtAllowUnsolicited(boolean jwtAllowUnsolicited) {
            this.jwtAllowUnsolicited = jwtAllowUnsolicited;
            return this;
        }

        public Builder formUsernameField(String formUsernameField) {
            this.formUsernameField = formUsernameField;
            return this;
        }

        public Builder formPasswordField(String formPasswordField) {
            this.formPasswordField = formPasswordField;
            return this;
        }

        public Builder formSubjectField(String formSubjectField) {
            this.formSubjectField = formSubjectField;
            return this;
        }

        public Builder loginPath(String loginPath) {
            this.loginPath = loginPath;
            return this;
        }

        public Builder callbackPath(String callbackPath) {
            this.callbackPath = callbackPath;
            return this;
        }

        public Builder logoutPath(String logoutPath) {
            this.logoutPath = logoutPath;
            return this;
        }

        public Builder logoutNotificationPath(String logoutNotificationPath) {
            this.logoutNotificationPath = logoutNotificationPath;
            return this;
        }

        public Builder sessionCheckPath(String sessionCheckPath) {
            this.sessionCheckPath = sessionCheckPath;
            return this;
        }

        public Builder sessionCookieName(String sessionCookieName) {
            this.sessionCookieName = sessionCookieName;
            return this;
        }

        public Builder loginStateCookieName(String loginStateCookieName) {
            this.loginStateCookieName = loginStateCookieName;
            return this;
        }

        public Builder sessionTtlSeconds(long sessionTtlSeconds) {
            this.sessionTtlSeconds = sessionTtlSeconds;
            return this;
        }

        public Builder pendingLoginTtlSeconds(long pendingLoginTtlSeconds) {
            this.pendingLoginTtlSeconds = pendingLoginTtlSeconds;
            return this;
        }

        public Builder clockSkewSeconds(long clockSkewSeconds) {
            this.clockSkewSeconds = clockSkewSeconds;
            return this;
        }

        public Builder jwksCacheTtlSeconds(long jwksCacheTtlSeconds) {
            this.jwksCacheTtlSeconds = jwksCacheTtlSeconds;
            return this;
        }

        public Builder revocationTtlSeconds(long revocationTtlSeconds) {
            this.revocationTtlSeconds = revocationTtlSeconds;
            return this;
        }

        public Builder httpTimeoutSeconds(int httpTimeoutSeconds) {
            this.httpTimeoutSeconds = httpTimeoutSeconds;
            return this;
        }

        public Builder cookieSecure(Boolean cookieSecure) {
            this.cookieSecure = cookieSecure;
            return this;
        }

        public Builder introspectionEnabled(boolean introspectionEnabled) {
            this.introspectionEnabled = introspectionEnabled;
            return this;
        }

        public Builder logoutJwksUri(String logoutJwksUri) {
            this.logoutJwksUri = logoutJwksUri;
            return this;
        }

        public Builder openapiBaseUrl(String openapiBaseUrl) {
            this.openapiBaseUrl = openapiBaseUrl;
            return this;
        }

        public Builder rabbitmqUrl(String rabbitmqUrl) {
            this.rabbitmqUrl = rabbitmqUrl;
            return this;
        }

        public Builder rabbitmqExchange(String rabbitmqExchange) {
            this.rabbitmqExchange = rabbitmqExchange;
            return this;
        }

        public Builder rabbitmqRoutingKey(String rabbitmqRoutingKey) {
            this.rabbitmqRoutingKey = rabbitmqRoutingKey;
            return this;
        }

        public Builder rabbitmqQueue(String rabbitmqQueue) {
            this.rabbitmqQueue = rabbitmqQueue;
            return this;
        }

        public Config build() {
            return new Config(this);
        }
    }
}
