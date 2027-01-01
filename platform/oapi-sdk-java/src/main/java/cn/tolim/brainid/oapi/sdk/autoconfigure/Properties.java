package cn.tolim.brainid.oapi.sdk.autoconfigure;

import cn.tolim.brainid.oapi.sdk.config.Config;

import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Spring Boot configuration properties bound from the {@code brainid.*} namespace. */
@ConfigurationProperties(prefix = "brainid")
public class Properties {
    private String authBaseUrl;
    private String authInternalBaseUrl;
    private String appCode;
    private String clientId;
    private String clientSecret;
    private String redirectUri;
    private String postLogoutRedirectUri;
    private List<String> scopes;
    private String appId;
    private String protocol;
    private String casServiceUrl;
    private String samlSpEntityId;
    private String samlAcsUrl;
    private String samlIdpEntityId;
    private String samlIdpSsoUrl;
    private String samlIdpMetadataUrl;
    private String samlIdpCertificate;
    private String samlSpPrivateKey;
    private String samlSpEncryptionPrivateKey;
    private String samlNameIdFormat;
    private Boolean samlRequireSignature;
    private Boolean samlAllowUnsolicited;
    private String jwtPublicKey;
    private Boolean jwtAllowUnsolicited;
    private String formUsernameField;
    private String formPasswordField;
    private String formSubjectField;
    private String loginPath;
    private String callbackPath;
    private String logoutPath;
    private String logoutNotificationPath;
    private String sessionCheckPath;
    private String sessionCookieName;
    private String loginStateCookieName;
    private Long sessionTtlSeconds;
    private Long pendingLoginTtlSeconds;
    private Long clockSkewSeconds;
    private Long jwksCacheTtlSeconds;
    private Long revocationTtlSeconds;
    private Integer httpTimeoutSeconds;
    private Boolean cookieSecure;
    private Boolean introspectionEnabled;
    private String logoutJwksUri;
    private String openapiBaseUrl;
    private String rabbitmqUrl;
    private String rabbitmqExchange;
    private String rabbitmqRoutingKey;
    private String rabbitmqQueue;
    private List<String> protectedPrefixes = new ArrayList<>();

    public Properties() {
    }

    public Config toConfig() {
        Config.Builder builder = Config.builder()
                .authBaseUrl(authBaseUrl)
                .authInternalBaseUrl(authInternalBaseUrl)
                .appCode(appCode)
                .clientId(clientId)
                .clientSecret(clientSecret)
                .redirectUri(redirectUri)
                .postLogoutRedirectUri(postLogoutRedirectUri)
                .appId(appId)
                .loginPath(loginPath)
                .callbackPath(callbackPath)
                .logoutPath(logoutPath)
                .logoutNotificationPath(logoutNotificationPath)
                .sessionCheckPath(sessionCheckPath)
                .sessionCookieName(sessionCookieName)
                .loginStateCookieName(loginStateCookieName)
                .logoutJwksUri(logoutJwksUri)
                .openapiBaseUrl(openapiBaseUrl)
                .rabbitmqUrl(rabbitmqUrl)
                .rabbitmqExchange(rabbitmqExchange)
                .rabbitmqRoutingKey(rabbitmqRoutingKey)
                .rabbitmqQueue(rabbitmqQueue);
        if (scopes != null) {
            builder.scopes(scopes);
        }
        if (sessionTtlSeconds != null) {
            builder.sessionTtlSeconds(sessionTtlSeconds);
        }
        if (pendingLoginTtlSeconds != null) {
            builder.pendingLoginTtlSeconds(pendingLoginTtlSeconds);
        }
        if (clockSkewSeconds != null) {
            builder.clockSkewSeconds(clockSkewSeconds);
        }
        if (jwksCacheTtlSeconds != null) {
            builder.jwksCacheTtlSeconds(jwksCacheTtlSeconds);
        }
        if (revocationTtlSeconds != null) {
            builder.revocationTtlSeconds(revocationTtlSeconds);
        }
        if (httpTimeoutSeconds != null) {
            builder.httpTimeoutSeconds(httpTimeoutSeconds);
        }
        if (cookieSecure != null) {
            builder.cookieSecure(cookieSecure);
        }
        if (introspectionEnabled != null) {
            builder.introspectionEnabled(introspectionEnabled);
        }
        if (protocol != null) {
            builder.protocol(protocol);
        }
        if (casServiceUrl != null) {
            builder.casServiceUrl(casServiceUrl);
        }
        if (samlSpEntityId != null) {
            builder.samlSpEntityId(samlSpEntityId);
        }
        if (samlAcsUrl != null) {
            builder.samlAcsUrl(samlAcsUrl);
        }
        if (samlIdpEntityId != null) {
            builder.samlIdpEntityId(samlIdpEntityId);
        }
        if (samlIdpSsoUrl != null) {
            builder.samlIdpSsoUrl(samlIdpSsoUrl);
        }
        if (samlIdpMetadataUrl != null) {
            builder.samlIdpMetadataUrl(samlIdpMetadataUrl);
        }
        if (samlIdpCertificate != null) {
            builder.samlIdpCertificate(samlIdpCertificate);
        }
        if (samlSpPrivateKey != null) {
            builder.samlSpPrivateKey(samlSpPrivateKey);
        }
        if (samlSpEncryptionPrivateKey != null) {
            builder.samlSpEncryptionPrivateKey(samlSpEncryptionPrivateKey);
        }
        if (samlNameIdFormat != null) {
            builder.samlNameIdFormat(samlNameIdFormat);
        }
        if (samlRequireSignature != null) {
            builder.samlRequireSignature(samlRequireSignature);
        }
        if (samlAllowUnsolicited != null) {
            builder.samlAllowUnsolicited(samlAllowUnsolicited);
        }
        if (jwtPublicKey != null) {
            builder.jwtPublicKey(jwtPublicKey);
        }
        if (jwtAllowUnsolicited != null) {
            builder.jwtAllowUnsolicited(jwtAllowUnsolicited);
        }
        if (formUsernameField != null) {
            builder.formUsernameField(formUsernameField);
        }
        if (formPasswordField != null) {
            builder.formPasswordField(formPasswordField);
        }
        if (formSubjectField != null) {
            builder.formSubjectField(formSubjectField);
        }
        return builder.build();
    }

    public String getAuthBaseUrl() {
        return authBaseUrl;
    }

    public void setAuthBaseUrl(String authBaseUrl) {
        this.authBaseUrl = authBaseUrl;
    }

    public String getAuthInternalBaseUrl() {
        return authInternalBaseUrl;
    }

    public void setAuthInternalBaseUrl(String authInternalBaseUrl) {
        this.authInternalBaseUrl = authInternalBaseUrl;
    }

    public String getAppCode() {
        return appCode;
    }

    public void setAppCode(String appCode) {
        this.appCode = appCode;
    }

    public String getClientId() {
        return clientId;
    }

    public void setClientId(String clientId) {
        this.clientId = clientId;
    }

    public String getClientSecret() {
        return clientSecret;
    }

    public void setClientSecret(String clientSecret) {
        this.clientSecret = clientSecret;
    }

    public String getRedirectUri() {
        return redirectUri;
    }

    public void setRedirectUri(String redirectUri) {
        this.redirectUri = redirectUri;
    }

    public String getPostLogoutRedirectUri() {
        return postLogoutRedirectUri;
    }

    public void setPostLogoutRedirectUri(String postLogoutRedirectUri) {
        this.postLogoutRedirectUri = postLogoutRedirectUri;
    }

    public List<String> getScopes() {
        return scopes;
    }

    public void setScopes(List<String> scopes) {
        this.scopes = scopes;
    }

    public String getAppId() {
        return appId;
    }

    public void setAppId(String appId) {
        this.appId = appId;
    }

    public String getProtocol() {
        return protocol;
    }

    public void setProtocol(String protocol) {
        this.protocol = protocol;
    }

    public String getCasServiceUrl() {
        return casServiceUrl;
    }

    public void setCasServiceUrl(String casServiceUrl) {
        this.casServiceUrl = casServiceUrl;
    }

    public String getSamlSpEntityId() {
        return samlSpEntityId;
    }

    public void setSamlSpEntityId(String samlSpEntityId) {
        this.samlSpEntityId = samlSpEntityId;
    }

    public String getSamlAcsUrl() {
        return samlAcsUrl;
    }

    public void setSamlAcsUrl(String samlAcsUrl) {
        this.samlAcsUrl = samlAcsUrl;
    }

    public String getSamlIdpEntityId() {
        return samlIdpEntityId;
    }

    public void setSamlIdpEntityId(String samlIdpEntityId) {
        this.samlIdpEntityId = samlIdpEntityId;
    }

    public String getSamlIdpSsoUrl() {
        return samlIdpSsoUrl;
    }

    public void setSamlIdpSsoUrl(String samlIdpSsoUrl) {
        this.samlIdpSsoUrl = samlIdpSsoUrl;
    }

    public String getSamlIdpMetadataUrl() {
        return samlIdpMetadataUrl;
    }

    public void setSamlIdpMetadataUrl(String samlIdpMetadataUrl) {
        this.samlIdpMetadataUrl = samlIdpMetadataUrl;
    }

    public String getSamlIdpCertificate() {
        return samlIdpCertificate;
    }

    public void setSamlIdpCertificate(String samlIdpCertificate) {
        this.samlIdpCertificate = samlIdpCertificate;
    }

    public String getSamlSpPrivateKey() {
        return samlSpPrivateKey;
    }

    public void setSamlSpPrivateKey(String samlSpPrivateKey) {
        this.samlSpPrivateKey = samlSpPrivateKey;
    }

    public String getSamlSpEncryptionPrivateKey() {
        return samlSpEncryptionPrivateKey;
    }

    public void setSamlSpEncryptionPrivateKey(String samlSpEncryptionPrivateKey) {
        this.samlSpEncryptionPrivateKey = samlSpEncryptionPrivateKey;
    }

    public String getSamlNameIdFormat() {
        return samlNameIdFormat;
    }

    public void setSamlNameIdFormat(String samlNameIdFormat) {
        this.samlNameIdFormat = samlNameIdFormat;
    }

    public Boolean getSamlRequireSignature() {
        return samlRequireSignature;
    }

    public void setSamlRequireSignature(Boolean samlRequireSignature) {
        this.samlRequireSignature = samlRequireSignature;
    }

    public String getJwtPublicKey() {
        return jwtPublicKey;
    }

    public void setJwtPublicKey(String jwtPublicKey) {
        this.jwtPublicKey = jwtPublicKey;
    }

    public String getFormUsernameField() {
        return formUsernameField;
    }

    public void setFormUsernameField(String formUsernameField) {
        this.formUsernameField = formUsernameField;
    }

    public String getFormPasswordField() {
        return formPasswordField;
    }

    public void setFormPasswordField(String formPasswordField) {
        this.formPasswordField = formPasswordField;
    }

    public String getFormSubjectField() {
        return formSubjectField;
    }

    public void setFormSubjectField(String formSubjectField) {
        this.formSubjectField = formSubjectField;
    }

    public String getLoginPath() {
        return loginPath;
    }

    public void setLoginPath(String loginPath) {
        this.loginPath = loginPath;
    }

    public String getCallbackPath() {
        return callbackPath;
    }

    public void setCallbackPath(String callbackPath) {
        this.callbackPath = callbackPath;
    }

    public String getLogoutPath() {
        return logoutPath;
    }

    public void setLogoutPath(String logoutPath) {
        this.logoutPath = logoutPath;
    }

    public String getLogoutNotificationPath() {
        return logoutNotificationPath;
    }

    public void setLogoutNotificationPath(String logoutNotificationPath) {
        this.logoutNotificationPath = logoutNotificationPath;
    }

    public String getSessionCheckPath() {
        return sessionCheckPath;
    }

    public void setSessionCheckPath(String sessionCheckPath) {
        this.sessionCheckPath = sessionCheckPath;
    }

    public String getSessionCookieName() {
        return sessionCookieName;
    }

    public void setSessionCookieName(String sessionCookieName) {
        this.sessionCookieName = sessionCookieName;
    }

    public Long getSessionTtlSeconds() {
        return sessionTtlSeconds;
    }

    public void setSessionTtlSeconds(Long sessionTtlSeconds) {
        this.sessionTtlSeconds = sessionTtlSeconds;
    }

    public Long getPendingLoginTtlSeconds() {
        return pendingLoginTtlSeconds;
    }

    public void setPendingLoginTtlSeconds(Long pendingLoginTtlSeconds) {
        this.pendingLoginTtlSeconds = pendingLoginTtlSeconds;
    }

    public Long getClockSkewSeconds() {
        return clockSkewSeconds;
    }

    public void setClockSkewSeconds(Long clockSkewSeconds) {
        this.clockSkewSeconds = clockSkewSeconds;
    }

    public Long getJwksCacheTtlSeconds() {
        return jwksCacheTtlSeconds;
    }

    public void setJwksCacheTtlSeconds(Long jwksCacheTtlSeconds) {
        this.jwksCacheTtlSeconds = jwksCacheTtlSeconds;
    }

    public Long getRevocationTtlSeconds() {
        return revocationTtlSeconds;
    }

    public void setRevocationTtlSeconds(Long revocationTtlSeconds) {
        this.revocationTtlSeconds = revocationTtlSeconds;
    }

    public Integer getHttpTimeoutSeconds() {
        return httpTimeoutSeconds;
    }

    public void setHttpTimeoutSeconds(Integer httpTimeoutSeconds) {
        this.httpTimeoutSeconds = httpTimeoutSeconds;
    }

    public Boolean getCookieSecure() {
        return cookieSecure;
    }

    public void setCookieSecure(Boolean cookieSecure) {
        this.cookieSecure = cookieSecure;
    }

    public Boolean getIntrospectionEnabled() {
        return introspectionEnabled;
    }

    public void setIntrospectionEnabled(Boolean introspectionEnabled) {
        this.introspectionEnabled = introspectionEnabled;
    }

    public String getLogoutJwksUri() {
        return logoutJwksUri;
    }

    public void setLogoutJwksUri(String logoutJwksUri) {
        this.logoutJwksUri = logoutJwksUri;
    }

    public String getOpenapiBaseUrl() {
        return openapiBaseUrl;
    }

    public void setOpenapiBaseUrl(String openapiBaseUrl) {
        this.openapiBaseUrl = openapiBaseUrl;
    }

    public String getRabbitmqUrl() {
        return rabbitmqUrl;
    }

    public void setRabbitmqUrl(String rabbitmqUrl) {
        this.rabbitmqUrl = rabbitmqUrl;
    }

    public String getRabbitmqExchange() {
        return rabbitmqExchange;
    }

    public void setRabbitmqExchange(String rabbitmqExchange) {
        this.rabbitmqExchange = rabbitmqExchange;
    }

    public String getRabbitmqRoutingKey() {
        return rabbitmqRoutingKey;
    }

    public void setRabbitmqRoutingKey(String rabbitmqRoutingKey) {
        this.rabbitmqRoutingKey = rabbitmqRoutingKey;
    }

    public String getRabbitmqQueue() {
        return rabbitmqQueue;
    }

    public void setRabbitmqQueue(String rabbitmqQueue) {
        this.rabbitmqQueue = rabbitmqQueue;
    }

    public List<String> getProtectedPrefixes() {
        return protectedPrefixes;
    }

    public void setProtectedPrefixes(List<String> protectedPrefixes) {
        this.protectedPrefixes = protectedPrefixes;
    }

    public String getLoginStateCookieName() {
        return loginStateCookieName;
    }

    public void setLoginStateCookieName(String loginStateCookieName) {
        this.loginStateCookieName = loginStateCookieName;
    }

    public Boolean getSamlAllowUnsolicited() {
        return samlAllowUnsolicited;
    }

    public void setSamlAllowUnsolicited(Boolean samlAllowUnsolicited) {
        this.samlAllowUnsolicited = samlAllowUnsolicited;
    }

    public Boolean getJwtAllowUnsolicited() {
        return jwtAllowUnsolicited;
    }

    public void setJwtAllowUnsolicited(Boolean jwtAllowUnsolicited) {
        this.jwtAllowUnsolicited = jwtAllowUnsolicited;
    }
}
