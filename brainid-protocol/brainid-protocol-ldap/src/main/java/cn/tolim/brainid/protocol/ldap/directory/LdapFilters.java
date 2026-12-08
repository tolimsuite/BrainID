package cn.tolim.brainid.protocol.ldap.directory;

import cn.tolim.brainid.protocol.ldap.error.LdapDirectoryException;
import cn.tolim.brainid.protocol.ldap.error.LdapErrorCodes;
import com.unboundid.ldap.sdk.Filter;
import com.unboundid.ldap.sdk.LDAPException;

public final class LdapFilters {

    private static final String LOGIN_PLACEHOLDER = "{0}";

    private LdapFilters() {
    }

    public static Filter userFilter(String template, String loginName) {
        return create(template.replace(LOGIN_PLACEHOLDER, Filter.encodeValue(loginName)));
    }

    public static Filter directoryFilter(String template) {
        return create(template.replace(LOGIN_PLACEHOLDER, "*"));
    }

    private static Filter create(String filterString) {
        try {
            return Filter.create(filterString);
        } catch (LDAPException e) {
            throw new LdapDirectoryException(
                    LdapErrorCodes.FILTER_INVALID, "ldap search filter is not valid", e);
        }
    }
}