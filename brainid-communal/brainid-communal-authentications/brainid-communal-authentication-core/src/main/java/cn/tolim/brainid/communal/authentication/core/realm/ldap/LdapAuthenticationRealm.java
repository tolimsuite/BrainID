package cn.tolim.brainid.communal.authentication.core.realm.ldap;

import cn.tolim.brainid.communal.authentication.core.realm.AbstractAuthenticationRealm;
import cn.tolim.brainid.communal.authentication.core.realm.IAuthenticationServer;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

public class LdapAuthenticationRealm extends AbstractAuthenticationRealm {
    private static final Logger _logger = LoggerFactory.getLogger(LdapAuthenticationRealm.class);

    @NotNull
    @Size(min = 1)
    private List<IAuthenticationServer> ldapServers;

    private boolean ldapSupport;

    public LdapAuthenticationRealm() {

    }

    public LdapAuthenticationRealm(boolean ldapSupport) {
        this.ldapSupport = ldapSupport;
    }

    public LdapAuthenticationRealm(JdbcTemplate jdbcTemplate) {
        super(jdbcTemplate);
    }

    @Override
    public boolean passwordMatches(UserInfo userInfo, String password) {
        boolean isAuthenticated = false;
        for (final IAuthenticationServer ldapServer : this.ldapServers) {
            String username = userInfo.getUsername();
            if (ldapServer.isMapping()) {
                username = userInfo.getWindowsAccount();
            }
            _logger.debug("Attempting to authenticate {} at {}", username, ldapServer);
            try {
                isAuthenticated = ldapServer.authenticate(username, password);
            } catch (Exception e) {
                _logger.debug("Attempting Authenticated fail .");
            }
            if (isAuthenticated) {
                return true;
            }
        }
        return false;
    }

    public void setLdapServers(List<IAuthenticationServer> ldapServers) {
        this.ldapServers = ldapServers;
    }

    public boolean isLdapSupport() {
        return ldapSupport;
    }

    public void setLdapSupport(boolean ldapSupport) {
        this.ldapSupport = ldapSupport;
    }

}
