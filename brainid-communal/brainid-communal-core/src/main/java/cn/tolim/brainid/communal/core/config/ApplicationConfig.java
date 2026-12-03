package cn.tolim.brainid.communal.core.config;

import cn.tolim.brainid.communal.core.constant.database.ConstsDatabase;
import cn.tolim.brainid.communal.core.constant.database.ConstsPersistence;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Component;

@Component
@Configuration
public class ApplicationConfig {

    static String databaseProduct = ConstsDatabase.POSTGRESQL;
    @Value("${brainid.server.basedomain}")
    String baseDomainName;
    @Value("${brainid.server.domain}")
    String domainName;
    @Value("${brainid.server.name}")
    String serverName;
    @Value("${brainid.server.uri}")
    String serverPrefix;
    @Value("${brainid.server.default.uri}")
    String defaultUri;
    @Value("${brainid.server.mgpt.uri}")
    String mgptUri;
    @Value("${brainid.server.persistence}")
    int persistence;
    @Autowired
    EmailConfig emailConfig;
    @Autowired
    CharacterEncodingConfig characterEncodingConfig;
    @Autowired
    LoginConfig loginConfig;
    @Value("${brainid.server.authz.uri}")
    private String authzUri;
    @Value("${brainid.server.frontend.uri:${brainid.server.authz.uri}}")
    private String frontendUri;
    @Value("${server.port:8080}")
    private int port;
    @Value("${brainid.notices.visible:false}")
    private boolean noticesVisible;


    public ApplicationConfig() {
        super();
    }

    public static String getDatabaseProduct() {
        return databaseProduct;
    }

    public static void setDatabaseProduct(String databaseProduct) {
        ApplicationConfig.databaseProduct = databaseProduct;
    }

    public int getPort() {
        return port;
    }

    public void setPort(int port) {
        this.port = port;
    }

    public CharacterEncodingConfig getCharacterEncodingConfig() {
        return characterEncodingConfig;
    }

    public void setCharacterEncodingConfig(CharacterEncodingConfig characterEncodingConfig) {
        this.characterEncodingConfig = characterEncodingConfig;
    }

    public LoginConfig getLoginConfig() {
        return loginConfig;
    }

    public void setLoginConfig(LoginConfig loginConfig) {
        this.loginConfig = loginConfig;
    }

    public String getServerName() {
        return serverName;
    }

    public void setServerName(String serverName) {
        this.serverName = serverName;
    }

    public String getServerPrefix() {
        return serverPrefix;
    }

    public void setServerPrefix(String serverPrefix) {
        this.serverPrefix = serverPrefix;
    }

    public String getFrontendUri() {
        return frontendUri;
    }

    public void setFrontendUri(String frontendUri) {
        this.frontendUri = frontendUri;
    }

    public String getDomainName() {
        return domainName;
    }

    public void setDomainName(String domainName) {
        this.domainName = domainName;

    }

    public String getBaseDomainName() {
        return baseDomainName;
    }

    public void setBaseDomainName(String baseDomainName) {
        this.baseDomainName = baseDomainName;
    }

    public EmailConfig getEmailConfig() {
        return emailConfig;
    }

    public void setEmailConfig(EmailConfig emailConfig) {
        this.emailConfig = emailConfig;
    }

    public String getDefaultUri() {
        return defaultUri;
    }

    public void setDefaultUri(String defaultUri) {
        this.defaultUri = defaultUri;
    }

    public int getPersistence() {
        return persistence;
    }

    public void setPersistence(int persistence) {
        this.persistence = persistence;
    }

    public boolean isPersistenceRedis() {
        return persistence == ConstsPersistence.REDIS;
    }

    public boolean isPersistenceInmemory() {
        return persistence == ConstsPersistence.INMEMORY;
    }

    public String getMgptUri() {
        return mgptUri;
    }

    public void setMgptUri(String mgptUri) {
        this.mgptUri = mgptUri;
    }

    public String getAuthzUri() {
        return authzUri;
    }

    public void setAuthzUri(String authzUri) {
        this.authzUri = authzUri;
    }

    public boolean isNoticesVisible() {
        return noticesVisible;
    }

    public void setNoticesVisible(boolean noticesVisible) {
        this.noticesVisible = noticesVisible;
    }

    @Override
    public String toString() {
        StringBuilder builder = new StringBuilder();
        builder.append("ApplicationConfig [emailConfig=");
        builder.append(emailConfig);
        builder.append(", characterEncodingConfig=");
        builder.append(characterEncodingConfig);
        builder.append(", loginConfig=");
        builder.append(loginConfig);
        builder.append(", baseDomainName=");
        builder.append(baseDomainName);
        builder.append(", domainName=");
        builder.append(domainName);
        builder.append(", serverName=");
        builder.append(serverName);
        builder.append(", serverPrefix=");
        builder.append(serverPrefix);
        builder.append(", defaultUri=");
        builder.append(defaultUri);
        builder.append(", managementUri=");
        builder.append(mgptUri);
        builder.append(", port=");
        builder.append(port);
        builder.append(", authzUri=");
        builder.append(authzUri);
        builder.append("]");
        return builder.toString();
    }

}
