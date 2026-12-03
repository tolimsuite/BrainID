package cn.tolim.brainid.communal.authentication.social.oauth.config;

import cn.tolim.brainid.communal.authentication.social.oauth.http.HttpConfig;
import org.apache.commons.lang3.StringUtils;

import java.util.List;

public class AuthConfig {

    private String clientId;
    private String clientSecret;
    private String redirectUri;
    private String serverUrl;
    private String alipayPublicKey;
    private boolean unionId;
    private String stackOverflowKey;
    private String agentId;
    private String usertype;
    private String domainPrefix;
    private HttpConfig httpConfig;
    private boolean ignoreCheckState;
    private List<String> scopes;
    private String deviceId;
    private Integer clientOsType;
    private String packId;
    private boolean pkce;
    private String authServerId;
    private boolean ignoreCheckRedirectUri;
    private String tenantId;
    private String kid;
    private String teamId;
    private String loginType = "CorpApp";
    private String lang = "zh";
    private String dingTalkOrgType;
    private String dingTalkCorpId;
    private boolean dingTalkExclusiveLogin;
    private String dingTalkExclusiveCorpId;

    public AuthConfig() {
    }

    public AuthConfig(String clientId, String clientSecret, String redirectUri, String serverUrl,
                      String alipayPublicKey, boolean unionId, String stackOverflowKey, String agentId,
                      String usertype, String domainPrefix, HttpConfig httpConfig,
                      boolean ignoreCheckState, List<String> scopes, String deviceId,
                      Integer clientOsType, String packId, boolean pkce, String authServerId,
                      boolean ignoreCheckRedirectUri, String tenantId, String kid, String teamId,
                      String loginType, String lang, String dingTalkOrgType, String dingTalkCorpId,
                      boolean dingTalkExclusiveLogin, String dingTalkExclusiveCorpId) {
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.redirectUri = redirectUri;
        this.serverUrl = serverUrl;
        this.alipayPublicKey = alipayPublicKey;
        this.unionId = unionId;
        this.stackOverflowKey = stackOverflowKey;
        this.agentId = agentId;
        this.usertype = usertype;
        this.domainPrefix = domainPrefix;
        this.httpConfig = httpConfig;
        this.ignoreCheckState = ignoreCheckState;
        this.scopes = scopes;
        this.deviceId = deviceId;
        this.clientOsType = clientOsType;
        this.packId = packId;
        this.pkce = pkce;
        this.authServerId = authServerId;
        this.ignoreCheckRedirectUri = ignoreCheckRedirectUri;
        this.tenantId = tenantId;
        this.kid = kid;
        this.teamId = teamId;
        this.loginType = loginType;
        this.lang = lang;
        this.dingTalkOrgType = dingTalkOrgType;
        this.dingTalkCorpId = dingTalkCorpId;
        this.dingTalkExclusiveLogin = dingTalkExclusiveLogin;
        this.dingTalkExclusiveCorpId = dingTalkExclusiveCorpId;
    }

    public AuthConfig(String clientId, String clientSecret, String redirectUri,
                      String alipayPublicKey, boolean unionId, String stackOverflowKey, String agentId,
                      String usertype, String domainPrefix, HttpConfig httpConfig,
                      boolean ignoreCheckState, List<String> scopes, String deviceId,
                      Integer clientOsType, String packId, boolean pkce, String authServerId,
                      boolean ignoreCheckRedirectUri, String tenantId, String kid, String teamId,
                      String loginType, String lang, String dingTalkOrgType, String dingTalkCorpId,
                      boolean dingTalkExclusiveLogin, String dingTalkExclusiveCorpId) {
        this(clientId, clientSecret, redirectUri, null, alipayPublicKey, unionId, stackOverflowKey,
                agentId, usertype, domainPrefix, httpConfig, ignoreCheckState, scopes, deviceId,
                clientOsType, packId, pkce, authServerId, ignoreCheckRedirectUri, tenantId, kid,
                teamId, loginType, lang, dingTalkOrgType, dingTalkCorpId, dingTalkExclusiveLogin,
                dingTalkExclusiveCorpId);
    }

    public static Builder builder() {
        return new Builder();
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

    public String getServerUrl() {
        return serverUrl;
    }

    public void setServerUrl(String serverUrl) {
        this.serverUrl = serverUrl;
    }

    public String getAlipayPublicKey() {
        return alipayPublicKey;
    }

    public void setAlipayPublicKey(String alipayPublicKey) {
        this.alipayPublicKey = alipayPublicKey;
    }

    public boolean isUnionId() {
        return unionId;
    }

    public void setUnionId(boolean unionId) {
        this.unionId = unionId;
    }

    public String getStackOverflowKey() {
        return stackOverflowKey;
    }

    public void setStackOverflowKey(String stackOverflowKey) {
        this.stackOverflowKey = stackOverflowKey;
    }

    public String getAgentId() {
        return agentId;
    }

    public void setAgentId(String agentId) {
        this.agentId = agentId;
    }

    public String getUsertype() {
        return usertype;
    }

    public void setUsertype(String usertype) {
        this.usertype = usertype;
    }

    public String getDomainPrefix() {
        return domainPrefix;
    }

    public void setDomainPrefix(String domainPrefix) {
        this.domainPrefix = domainPrefix;
    }

    public HttpConfig getHttpConfig() {
        return httpConfig;
    }

    public void setHttpConfig(HttpConfig httpConfig) {
        this.httpConfig = httpConfig;
    }

    public boolean isIgnoreCheckState() {
        return ignoreCheckState;
    }

    public void setIgnoreCheckState(boolean ignoreCheckState) {
        this.ignoreCheckState = ignoreCheckState;
    }

    public List<String> getScopes() {
        return scopes;
    }

    public void setScopes(List<String> scopes) {
        this.scopes = scopes;
    }

    public String getDeviceId() {
        return deviceId;
    }

    public void setDeviceId(String deviceId) {
        this.deviceId = deviceId;
    }

    public Integer getClientOsType() {
        return clientOsType;
    }

    public void setClientOsType(Integer clientOsType) {
        this.clientOsType = clientOsType;
    }

    public String getPackId() {
        return packId;
    }

    public void setPackId(String packId) {
        this.packId = packId;
    }

    public boolean isPkce() {
        return pkce;
    }

    public void setPkce(boolean pkce) {
        this.pkce = pkce;
    }

    public String getAuthServerId() {
        return StringUtils.isEmpty(authServerId) ? "default" : authServerId;
    }

    public void setAuthServerId(String authServerId) {
        this.authServerId = authServerId;
    }

    public boolean isIgnoreCheckRedirectUri() {
        return ignoreCheckRedirectUri;
    }

    public void setIgnoreCheckRedirectUri(boolean ignoreCheckRedirectUri) {
        this.ignoreCheckRedirectUri = ignoreCheckRedirectUri;
    }

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    public String getKid() {
        return kid;
    }

    public void setKid(String kid) {
        this.kid = kid;
    }

    public String getTeamId() {
        return teamId;
    }

    public void setTeamId(String teamId) {
        this.teamId = teamId;
    }

    public String getLoginType() {
        return loginType;
    }

    public void setLoginType(String loginType) {
        this.loginType = loginType;
    }

    public String getLang() {
        return lang;
    }

    public void setLang(String lang) {
        this.lang = lang;
    }

    public String getDingTalkOrgType() {
        return dingTalkOrgType;
    }

    public void setDingTalkOrgType(String dingTalkOrgType) {
        this.dingTalkOrgType = dingTalkOrgType;
    }

    public String getDingTalkCorpId() {
        return dingTalkCorpId;
    }

    public void setDingTalkCorpId(String dingTalkCorpId) {
        this.dingTalkCorpId = dingTalkCorpId;
    }

    public boolean isDingTalkExclusiveLogin() {
        return dingTalkExclusiveLogin;
    }

    public void setDingTalkExclusiveLogin(boolean dingTalkExclusiveLogin) {
        this.dingTalkExclusiveLogin = dingTalkExclusiveLogin;
    }

    public String getDingTalkExclusiveCorpId() {
        return dingTalkExclusiveCorpId;
    }

    public void setDingTalkExclusiveCorpId(String dingTalkExclusiveCorpId) {
        this.dingTalkExclusiveCorpId = dingTalkExclusiveCorpId;
    }

    public static final class Builder {
        private String clientId;
        private String clientSecret;
        private String redirectUri;
        private String serverUrl;
        private String alipayPublicKey;
        private boolean unionId;
        private String stackOverflowKey;
        private String agentId;
        private String usertype;
        private String domainPrefix;
        private HttpConfig httpConfig;
        private boolean ignoreCheckState;
        private List<String> scopes;
        private String deviceId;
        private Integer clientOsType;
        private String packId;
        private boolean pkce;
        private String authServerId;
        private boolean ignoreCheckRedirectUri;
        private String tenantId;
        private String kid;
        private String teamId;
        private String loginType = "CorpApp";
        private String lang = "zh";
        private String dingTalkOrgType;
        private String dingTalkCorpId;
        private boolean dingTalkExclusiveLogin;
        private String dingTalkExclusiveCorpId;

        private Builder() {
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

        public Builder serverUrl(String serverUrl) {
            this.serverUrl = serverUrl;
            return this;
        }

        public Builder alipayPublicKey(String alipayPublicKey) {
            this.alipayPublicKey = alipayPublicKey;
            return this;
        }

        public Builder unionId(boolean unionId) {
            this.unionId = unionId;
            return this;
        }

        public Builder stackOverflowKey(String stackOverflowKey) {
            this.stackOverflowKey = stackOverflowKey;
            return this;
        }

        public Builder agentId(String agentId) {
            this.agentId = agentId;
            return this;
        }

        public Builder usertype(String usertype) {
            this.usertype = usertype;
            return this;
        }

        public Builder domainPrefix(String domainPrefix) {
            this.domainPrefix = domainPrefix;
            return this;
        }

        public Builder httpConfig(HttpConfig httpConfig) {
            this.httpConfig = httpConfig;
            return this;
        }

        public Builder ignoreCheckState(boolean ignoreCheckState) {
            this.ignoreCheckState = ignoreCheckState;
            return this;
        }

        public Builder scopes(List<String> scopes) {
            this.scopes = scopes;
            return this;
        }

        public Builder deviceId(String deviceId) {
            this.deviceId = deviceId;
            return this;
        }

        public Builder clientOsType(Integer clientOsType) {
            this.clientOsType = clientOsType;
            return this;
        }

        public Builder packId(String packId) {
            this.packId = packId;
            return this;
        }

        public Builder pkce(boolean pkce) {
            this.pkce = pkce;
            return this;
        }

        public Builder authServerId(String authServerId) {
            this.authServerId = authServerId;
            return this;
        }

        public Builder ignoreCheckRedirectUri(boolean ignoreCheckRedirectUri) {
            this.ignoreCheckRedirectUri = ignoreCheckRedirectUri;
            return this;
        }

        public Builder tenantId(String tenantId) {
            this.tenantId = tenantId;
            return this;
        }

        public Builder kid(String kid) {
            this.kid = kid;
            return this;
        }

        public Builder teamId(String teamId) {
            this.teamId = teamId;
            return this;
        }

        public Builder loginType(String loginType) {
            this.loginType = loginType;
            return this;
        }

        public Builder lang(String lang) {
            this.lang = lang;
            return this;
        }

        public Builder dingTalkOrgType(String dingTalkOrgType) {
            this.dingTalkOrgType = dingTalkOrgType;
            return this;
        }

        public Builder dingTalkCorpId(String dingTalkCorpId) {
            this.dingTalkCorpId = dingTalkCorpId;
            return this;
        }

        public Builder dingTalkExclusiveLogin(boolean dingTalkExclusiveLogin) {
            this.dingTalkExclusiveLogin = dingTalkExclusiveLogin;
            return this;
        }

        public Builder dingTalkExclusiveCorpId(String dingTalkExclusiveCorpId) {
            this.dingTalkExclusiveCorpId = dingTalkExclusiveCorpId;
            return this;
        }

        public AuthConfig build() {
            return new AuthConfig(clientId, clientSecret, redirectUri, serverUrl, alipayPublicKey,
                    unionId, stackOverflowKey, agentId, usertype, domainPrefix, httpConfig,
                    ignoreCheckState, scopes, deviceId, clientOsType, packId, pkce, authServerId,
                    ignoreCheckRedirectUri, tenantId, kid, teamId, loginType, lang, dingTalkOrgType,
                    dingTalkCorpId, dingTalkExclusiveLogin, dingTalkExclusiveCorpId);
        }
    }
}
