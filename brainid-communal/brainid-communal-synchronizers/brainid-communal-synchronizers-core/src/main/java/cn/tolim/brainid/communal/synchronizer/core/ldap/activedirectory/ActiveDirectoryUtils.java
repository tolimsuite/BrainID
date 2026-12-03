package cn.tolim.brainid.communal.synchronizer.core.ldap.activedirectory;

import cn.tolim.brainid.communal.synchronizer.core.ldap.LdapUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.naming.Context;
import javax.naming.directory.DirContext;
import javax.naming.directory.SearchControls;
import java.util.Properties;

public class ActiveDirectoryUtils extends LdapUtils {
    private static final Logger _logger = LoggerFactory.getLogger(ActiveDirectoryUtils.class);

    protected String domain;

    String activeDirectoryDomain;

    public ActiveDirectoryUtils() {
        super();
    }

    public ActiveDirectoryUtils(String providerUrl, String principal, String credentials, String baseDN,
                                String domain) {
        this.providerUrl = providerUrl;
        this.principal = principal;
        this.credentials = credentials;
        this.searchScope = SearchControls.SUBTREE_SCOPE;
        this.baseDN = baseDN;
        this.domain = domain.toUpperCase();
    }

    public ActiveDirectoryUtils(String providerUrl, String principal, String credentials, String domain) {
        this.providerUrl = providerUrl;
        this.principal = principal;
        this.credentials = credentials;
        this.searchScope = SearchControls.SUBTREE_SCOPE;
        this.domain = domain.toUpperCase();
    }

    public ActiveDirectoryUtils(DirContext dirContext) {
        super();
        this.ctx = dirContext;
    }

    @Override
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

            if (domain.indexOf(".") > -1) {
                activeDirectoryDomain = domain.substring(0, domain.indexOf("."));
            } else {
                activeDirectoryDomain = domain;
            }

            _logger.info("PROVIDER_DOMAIN : {} for {}", activeDirectoryDomain, domain);
            String activeDirectoryPrincipal = activeDirectoryDomain + "\\" + principal;
            _logger.debug("Active Directory SECURITY_PRINCIPAL : {}", activeDirectoryPrincipal);
            props.setProperty(Context.SECURITY_PRINCIPAL, activeDirectoryPrincipal);
            props.setProperty(Context.SECURITY_CREDENTIALS, credentials);

            configureSsl(props);
            props.put(Context.REFERRAL, "follow");
        }
    }

    public String getDomain() {
        return domain;
    }

    public void setDomain(String domain) {
        this.domain = domain.toUpperCase();
    }

}
