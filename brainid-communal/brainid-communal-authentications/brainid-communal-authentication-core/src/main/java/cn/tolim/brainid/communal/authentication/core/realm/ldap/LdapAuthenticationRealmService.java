package cn.tolim.brainid.communal.authentication.core.realm.ldap;

import cn.tolim.brainid.communal.authentication.core.realm.IAuthenticationServer;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.cnf.entity.CnfLdapContext;
import cn.tolim.brainid.communal.data.cnf.service.CnfLdapContextService;
import cn.tolim.brainid.communal.synchronizer.core.ldap.LdapUtils;
import cn.tolim.brainid.communal.synchronizer.core.ldap.activedirectory.ActiveDirectoryUtils;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

public class LdapAuthenticationRealmService {
    protected static final Cache<String, LdapAuthenticationRealm> ldapRealmStore =
            Caffeine.newBuilder()
                    .expireAfterWrite(60, TimeUnit.MINUTES)
                    .build();

    CnfLdapContextService ldapContextService;

    public LdapAuthenticationRealmService(CnfLdapContextService ldapContextService) {
        this.ldapContextService = ldapContextService;
    }

    public LdapAuthenticationRealm getByInstId(String instId) {
        LdapAuthenticationRealm authenticationRealm = ldapRealmStore.getIfPresent(instId);
        if (authenticationRealm == null) {
            List<CnfLdapContext> ldapContexts =
                    ldapContextService.find("where instid = ? and status = 1 ", new Object[]{instId}, new int[]{Types.VARCHAR});
            authenticationRealm = new LdapAuthenticationRealm(false);
            if (ldapContexts != null && ldapContexts.size() > 0) {
                authenticationRealm.setLdapSupport(true);
                List<IAuthenticationServer> ldapAuthenticationServers = new ArrayList<IAuthenticationServer>();
                for (CnfLdapContext ldapContext : ldapContexts) {
                    if ("ActiveDirectory".equalsIgnoreCase(ldapContext.getProduct())) {
                        ActiveDirectoryServer ldapServer = new ActiveDirectoryServer();
                        ActiveDirectoryUtils ldapUtils = new ActiveDirectoryUtils(
                                ldapContext.getProviderUrl(),
                                ldapContext.getPrincipal(),
                                PasswordReciprocal.getInstance().decoder(
                                        ldapContext.getCredentials()),
                                ldapContext.getMsadDomain());
                        ldapServer.setActiveDirectoryUtils(ldapUtils);
                        if ("YES".equalsIgnoreCase(ldapContext.getAccountMapping())) {
                            ldapServer.setMapping(true);
                        }
                        ldapAuthenticationServers.add(ldapServer);

                    } else {
                        StandardLdapServer standardLdapServer = new StandardLdapServer();
                        LdapUtils ldapUtils = new LdapUtils(
                                ldapContext.getProviderUrl(),
                                ldapContext.getPrincipal(),
                                PasswordReciprocal.getInstance().decoder(
                                        ldapContext.getCredentials()),
                                ldapContext.getBasedn());
                        standardLdapServer.setLdapUtils(ldapUtils);
                        standardLdapServer.setFilterAttribute(ldapContext.getFilters());
                        if ("YES".equalsIgnoreCase(ldapContext.getAccountMapping())) {
                            standardLdapServer.setMapping(true);
                        }
                        ldapAuthenticationServers.add(standardLdapServer);
                    }
                }
                authenticationRealm.setLdapServers(ldapAuthenticationServers);
            }
            ldapRealmStore.put(instId, authenticationRealm);
        }
        return authenticationRealm;

    }
}
