package cn.tolim.brainid.protocol.ldap;

import java.time.Duration;
import java.util.List;

import cn.tolim.brainid.protocol.ldap.config.LdapProperties;

public final class LdapPropertiesBuilder {

    private List<String> urls = List.of("ldap://127.0.0.1:389");
    private String bindDn = LdapTestDirectory.SERVICE_DN;
    private String bindPassword = LdapTestDirectory.SERVICE_PASSWORD;
    private String baseDn = LdapTestDirectory.BASE_DN;
    private String userSearchFilter = "(uid={0})";
    private String idAttribute = "uid";
    private String displayNameAttribute = "cn";
    private String emailAttribute = "mail";
    private String phoneAttribute = "mobile";
    private String activeAttribute;
    private boolean startTls;
    private Duration connectTimeout = Duration.ofSeconds(2);
    private Duration responseTimeout = Duration.ofSeconds(5);
    private int pageSize = 100;
    private int poolSize = 2;
    private String trustStore;
    private String trustStorePassword;
    private String trustStoreType = "PKCS12";

    private LdapPropertiesBuilder() {
    }

    public static LdapPropertiesBuilder create() {
        return new LdapPropertiesBuilder();
    }

    public static LdapPropertiesBuilder forDirectory(LdapTestDirectory directory) {
        return create().urls(List.of(directory.url()));
    }

    public LdapPropertiesBuilder urls(List<String> urls) {
        this.urls = urls;
        return this;
    }

    public LdapPropertiesBuilder bindDn(String bindDn) {
        this.bindDn = bindDn;
        return this;
    }

    public LdapPropertiesBuilder bindPassword(String bindPassword) {
        this.bindPassword = bindPassword;
        return this;
    }

    public LdapPropertiesBuilder baseDn(String baseDn) {
        this.baseDn = baseDn;
        return this;
    }

    public LdapPropertiesBuilder userSearchFilter(String userSearchFilter) {
        this.userSearchFilter = userSearchFilter;
        return this;
    }

    public LdapPropertiesBuilder idAttribute(String idAttribute) {
        this.idAttribute = idAttribute;
        return this;
    }

    public LdapPropertiesBuilder displayNameAttribute(String displayNameAttribute) {
        this.displayNameAttribute = displayNameAttribute;
        return this;
    }

    public LdapPropertiesBuilder emailAttribute(String emailAttribute) {
        this.emailAttribute = emailAttribute;
        return this;
    }

    public LdapPropertiesBuilder phoneAttribute(String phoneAttribute) {
        this.phoneAttribute = phoneAttribute;
        return this;
    }

    public LdapPropertiesBuilder activeAttribute(String activeAttribute) {
        this.activeAttribute = activeAttribute;
        return this;
    }

    public LdapPropertiesBuilder startTls(boolean startTls) {
        this.startTls = startTls;
        return this;
    }

    public LdapPropertiesBuilder connectTimeout(Duration connectTimeout) {
        this.connectTimeout = connectTimeout;
        return this;
    }

    public LdapPropertiesBuilder responseTimeout(Duration responseTimeout) {
        this.responseTimeout = responseTimeout;
        return this;
    }

    public LdapPropertiesBuilder pageSize(int pageSize) {
        this.pageSize = pageSize;
        return this;
    }

    public LdapPropertiesBuilder poolSize(int poolSize) {
        this.poolSize = poolSize;
        return this;
    }

    public LdapPropertiesBuilder trustStore(String trustStore, String trustStorePassword) {
        this.trustStore = trustStore;
        this.trustStorePassword = trustStorePassword;
        return this;
    }

    public LdapPropertiesBuilder trustStoreType(String trustStoreType) {
        this.trustStoreType = trustStoreType;
        return this;
    }

    public LdapProperties build() {
        return new LdapProperties(
                urls,
                bindDn,
                bindPassword,
                baseDn,
                userSearchFilter,
                idAttribute,
                displayNameAttribute,
                emailAttribute,
                phoneAttribute,
                activeAttribute,
                startTls,
                connectTimeout,
                responseTimeout,
                pageSize,
                poolSize,
                trustStore,
                trustStorePassword,
                trustStoreType);
    }
}