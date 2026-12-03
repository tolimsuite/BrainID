package cn.tolim.brainid.communal.synchronizer.core.ldap;

import cn.tolim.brainid.communal.crypto.keystore.KeyStoreLoadException;
import cn.tolim.brainid.communal.crypto.keystore.KeyStoreUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.naming.Context;
import javax.naming.NamingEnumeration;
import javax.naming.NamingException;
import javax.naming.directory.*;
import javax.naming.ldap.Control;
import javax.naming.ldap.InitialLdapContext;
import javax.naming.ldap.LdapContext;
import javax.naming.ldap.PagedResultsControl;
import javax.naming.ldap.PagedResultsResponseControl;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManagerFactory;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Properties;

public class LdapUtils {
    public static final String propertyBaseDN = "baseDN";
    public static final String propertyDomain = "domain";
    public static final String propertyTrustStore = "trustStore";
    public static final String propertyTrustStorePassword = "trustStorePassword";
    private static final int DEFAULT_SEARCH_PAGE_SIZE = 1000;
    private static final Logger _logger = LoggerFactory.getLogger(LdapUtils.class);
    protected DirContext ctx;
    protected String baseDN;
    protected String providerUrl;
    protected String principal;
    protected String credentials;
    protected String referral = "ignore";
    protected String trustStore;
    protected String trustStorePassword;
    protected SSLSocketFactory socketFactory;
    protected boolean ssl;
    protected int searchScope;
    protected Properties props;
    protected int searchPageSize;

    public LdapUtils() {
        super();
        this.searchScope = SearchControls.SUBTREE_SCOPE;
        this.searchPageSize = DEFAULT_SEARCH_PAGE_SIZE;
    }

    public LdapUtils(String providerUrl, String principal, String credentials) {
        this.providerUrl = providerUrl;
        this.principal = principal;
        this.credentials = credentials;
        this.searchScope = SearchControls.SUBTREE_SCOPE;
        this.searchPageSize = DEFAULT_SEARCH_PAGE_SIZE;
    }

    public LdapUtils(String providerUrl, String principal, String credentials, String baseDN) {
        this.providerUrl = providerUrl;
        this.principal = principal;
        this.credentials = credentials;
        this.searchScope = SearchControls.SUBTREE_SCOPE;
        this.searchPageSize = DEFAULT_SEARCH_PAGE_SIZE;
        this.baseDN = baseDN;
    }

    public LdapUtils(DirContext dirContext) {
        this();
        this.ctx = dirContext;
    }

    public static String getAttrStringValue(Attributes attrs, String elem) {
        StringBuffer values = new StringBuffer("");
        try {
            if (attrs.get(elem) != null) {
                for (int i = 0; i < attrs.get(elem).size(); i++) {
                    if (i == 0) {
                        values.append(attrs.get(elem).get(i).toString());
                    } else {
                        values.append(" , ").append(attrs.get(elem).get(i).toString());
                    }
                }
            }
        } catch (NamingException e) {
            _logger.error("Failed to read LDAP attribute '{}'", elem, e);
            throw new IllegalStateException("Failed to read LDAP attribute '" + elem + "'", e);
        }
        return values.toString();
    }

    public static String getAttrStringValue(Attribute attr) {
        StringBuffer values = new StringBuffer("");
        try {
            if (attr != null) {
                for (int i = 0; i < attr.size(); i++) {
                    if (i == 0) {
                        values.append(attr.get(i).toString());
                    } else {
                        values.append(" , ").append(attr.get(i).toString());
                    }
                }
            }
        } catch (NamingException e) {
            _logger.error("Failed to read LDAP attribute values", e);
            throw new IllegalStateException("Failed to read LDAP attribute values", e);
        }
        return values.toString();
    }

    public static String getAttributeStringValue(String attribute, HashMap<String, Attribute> attributeMap) throws NamingException {
        attribute = attribute.toLowerCase();
        if (null != attributeMap.get(attribute) && null != attributeMap.get(attribute).get()) {
            return attributeMap.get(attribute).get().toString();
        } else {
            return "";
        }
    }

    public void setSearchSubTreeScope() {
        this.searchScope = SearchControls.SUBTREE_SCOPE;
    }

    public void setSearchOneLevelScope() {
        this.searchScope = SearchControls.ONELEVEL_SCOPE;
    }

    protected DirContext InitialDirContext(Properties properties) {
        if (ctx == null) {
            ctx = createDirContext(properties);
        }
        return ctx;
    }

    protected DirContext createDirContext(Properties properties) {
        DirContext ctx = null;
        try {
            ctx = new InitialLdapContext(properties, null);
            _logger.info("connect to ldap {} seccessful.", providerUrl);
        } catch (NamingException e) {
            _logger.error("connect to ldap {}  fail.", providerUrl);
            _logger.error(e.getMessage());
        }
        return ctx;
    }

    protected void configureSsl(Properties properties) {
        if (usesTls()) {
            properties.put(Context.SECURITY_PROTOCOL, "ssl");
            if (hasCustomTlsConfiguration()) {
                properties.put("java.naming.ldap.factory.socket", LdapSslSocketFactory.class.getName());
            }
        }
    }

    private boolean usesTls() {
        return ssl && providerUrl.toLowerCase().startsWith("ldaps");
    }

    private boolean hasCustomTlsConfiguration() {
        return socketFactory != null || (trustStore != null && !trustStore.isBlank());
    }

    private SSLSocketFactory resolveSocketFactory() {
        if (socketFactory != null) {
            return socketFactory;
        }
        if (trustStore == null || trustStore.isBlank()) {
            return null;
        }
        try {
            byte[] keyStoreBytes = Files.readAllBytes(Path.of(trustStore));
            String password = trustStorePassword == null ? "" : trustStorePassword;
            return KeyStoreUtil.withKeyStore(
                    keyStoreBytes, keyStoreType(trustStore), password,
                    keyStore -> {
                        TrustManagerFactory trustManagerFactory = TrustManagerFactory.getInstance(
                                TrustManagerFactory.getDefaultAlgorithm());
                        trustManagerFactory.init(keyStore);
                        SSLContext sslContext = SSLContext.getInstance("TLS");
                        sslContext.init(null, trustManagerFactory.getTrustManagers(), null);
                        return sslContext.getSocketFactory();
                    });
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read LDAP trust store '" + trustStore + "'", e);
        } catch (KeyStoreLoadException e) {
            throw new IllegalStateException("Failed to initialize LDAP trust store '" + trustStore + "'", e);
        }
    }

    private static String keyStoreType(String keyStorePath) {
        String normalized = keyStorePath.toLowerCase();
        if (normalized.endsWith(".p12") || normalized.endsWith(".pfx")) {
            return "PKCS12";
        }
        return "JKS";
    }

    private DirContext connect(Properties properties) {
        SSLSocketFactory connectionSocketFactory = usesTls() ? resolveSocketFactory() : null;
        if (connectionSocketFactory == null) {
            return InitialDirContext(properties);
        }
        return LdapSslSocketFactory.withFactory(connectionSocketFactory, () -> InitialDirContext(properties));
    }

    protected void initEnvironment() {
        if (props == null) {
            _logger.debug("PROVIDER_URL {}", providerUrl);
            _logger.debug("SECURITY_PRINCIPAL {}", principal);
            // no log credentials
            props = new Properties();
            props.setProperty(Context.INITIAL_CONTEXT_FACTORY, "com.sun.jndi.ldap.LdapCtxFactory");
            props.setProperty(Context.URL_PKG_PREFIXES, "com.sun.jndi.url");
            props.setProperty(Context.REFERRAL, referral);
            props.setProperty(Context.SECURITY_AUTHENTICATION, "simple");

            props.setProperty(Context.PROVIDER_URL, providerUrl);
            props.setProperty(Context.SECURITY_PRINCIPAL, principal);
            props.setProperty(Context.SECURITY_CREDENTIALS, credentials);
            configureSsl(props);
            if (usesTls()) {
                props.put(Context.REFERRAL, "follow");
            }
        }
    }

    public DirContext openConnection() {
        initEnvironment();
        return connect(props);
    }

    public DirContext createConnection() {
        initEnvironment();
        SSLSocketFactory connectionSocketFactory = usesTls() ? resolveSocketFactory() : null;
        return connectionSocketFactory == null
                ? createDirContext(props)
                : LdapSslSocketFactory.withFactory(connectionSocketFactory, () -> createDirContext(props));
    }

    public List<SearchResult> search(String filter) throws NamingException {
        return search(filter, searchPageSize);
    }

    List<SearchResult> search(String filter, int pageSize) throws NamingException {
        if (pageSize <= 0) {
            throw new IllegalArgumentException("LDAP search page size must be positive but was " + pageSize);
        }
        DirContext connection = getConnection();
        if (connection == null) {
            throw new NamingException("LDAP connection to " + providerUrl + " is not available");
        }
        if (!(connection instanceof LdapContext ldapContext)) {
            throw new NamingException("LDAP connection to " + providerUrl + " does not support controls");
        }
        SearchControls controls = new SearchControls();
        controls.setSearchScope(searchScope);
        List<SearchResult> results = new ArrayList<>();
        byte[] cookie = null;
        try {
            do {
                ldapContext.setRequestControls(new Control[]{pagedResultsControl(pageSize, cookie)});
                NamingEnumeration<SearchResult> page = ldapContext.search(baseDN, filter, controls);
                try {
                    while (page.hasMore()) {
                        results.add(page.next());
                    }
                } finally {
                    page.close();
                }
                cookie = responseCookie(ldapContext.getResponseControls());
            } while (cookie != null && cookie.length > 0);
        } finally {
            ldapContext.setRequestControls(null);
        }
        return results;
    }

    private PagedResultsControl pagedResultsControl(int pageSize, byte[] cookie) throws NamingException {
        try {
            return new PagedResultsControl(pageSize, cookie, Control.CRITICAL);
        } catch (IOException e) {
            NamingException exception = new NamingException("Failed to build LDAP paged results control");
            exception.initCause(e);
            throw exception;
        }
    }

    private byte[] responseCookie(Control[] controls) {
        if (controls == null) {
            return null;
        }
        for (Control control : controls) {
            if (control instanceof PagedResultsResponseControl pagedResults) {
                return pagedResults.getCookie();
            }
        }
        return null;
    }

    public boolean authenticate() {
        openConnection();
        if (this.ctx != null) {
            close();
            return true;
        } else {
            return false;
        }
    }

    public void close() {
        close(this.ctx);
    }

    public void close(DirContext ctx) {
        if (null != ctx) {
            try {
                ctx.close();
            } catch (NamingException e) {
                _logger.warn("Failed to close LDAP context", e);
            } finally {
                ctx = null;
            }
        }
    }

    public DirContext getCtx() {
        return ctx;
    }

    public DirContext getConnection() {
        if (ctx == null) {
            openConnection();
        }

        return ctx;
    }

    public String getBaseDN() {
        return baseDN;
    }

    public void setBaseDN(String baseDN) {
        this.baseDN = baseDN;
    }

    public int getSearchScope() {
        return searchScope;
    }

    public String getProviderUrl() {
        return providerUrl;
    }

    public void setProviderUrl(String providerUrl) {
        this.providerUrl = providerUrl;
    }

    public String getPrincipal() {
        return principal;
    }

    public void setPrincipal(String principal) {
        this.principal = principal;
    }

    public String getCredentials() {
        return credentials;
    }

    public void setCredentials(String credentials) {
        this.credentials = credentials;
    }

    public String getTrustStore() {
        return trustStore;
    }

    public void setTrustStore(String trustStore) {
        this.trustStore = trustStore;
    }

    public SSLSocketFactory getSocketFactory() {
        return socketFactory;
    }

    public void setSocketFactory(SSLSocketFactory socketFactory) {
        this.socketFactory = socketFactory;
    }

    public boolean isSsl() {
        return ssl;
    }

    public void setSsl(boolean ssl) {
        this.ssl = ssl;
    }

    public String getReferral() {
        return referral;
    }

    public void setReferral(String referral) {
        this.referral = referral;
    }

    public String getTrustStorePassword() {
        return trustStorePassword;
    }

    public void setTrustStorePassword(String trustStorePassword) {
        this.trustStorePassword = trustStorePassword;
    }

    public class Product {
        public static final String ActiveDirectory = "ActiveDirectory";
        public static final String OpenLDAP = "OpenLDAP";
        public static final String StandardLDAP = "StandardLDAP";
    }
}
