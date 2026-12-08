package cn.tolim.brainid.protocol.ldap.auth;

import cn.tolim.brainid.core.identity.external.ExternalIdentityProfile;
import cn.tolim.brainid.protocol.ldap.config.LdapProperties;
import cn.tolim.brainid.protocol.ldap.connection.LdapConnectionFactory;
import cn.tolim.brainid.protocol.ldap.directory.LdapDirectoryClient;
import cn.tolim.brainid.protocol.ldap.directory.LdapEntryMapper;
import cn.tolim.brainid.protocol.ldap.directory.LdapFilters;
import cn.tolim.brainid.protocol.ldap.error.LdapAuthenticationException;
import cn.tolim.brainid.protocol.ldap.error.LdapDirectoryException;
import cn.tolim.brainid.protocol.ldap.error.LdapErrorCodes;
import cn.tolim.brainid.protocol.ldap.model.LdapSearchEntries;
import com.unboundid.ldap.sdk.Filter;
import com.unboundid.ldap.sdk.LDAPException;
import com.unboundid.ldap.sdk.ResultCode;
import com.unboundid.ldap.sdk.SearchResultEntry;

public final class LdapAuthenticator {

    private static final int LOGIN_SEARCH_SIZE_LIMIT = 2;

    private final LdapProperties properties;
    private final LdapDirectoryClient client;
    private final LdapConnectionFactory connectionFactory;
    private final LdapEntryMapper mapper;

    public LdapAuthenticator(
            LdapProperties properties, LdapDirectoryClient client, LdapConnectionFactory connectionFactory) {
        this.properties = properties;
        this.client = client;
        this.connectionFactory = connectionFactory;
        this.mapper = new LdapEntryMapper(properties);
    }

    public ExternalIdentityProfile authenticate(String loginName, String password) {
        if (loginName == null || loginName.isBlank() || password == null || password.isBlank()) {
            throw new LdapAuthenticationException();
        }
        Filter filter = LdapFilters.userFilter(properties.userSearchFilter(), loginName.strip());
        LdapSearchEntries matches =
                client.search(filter, mapper.requestedAttributeNames(), LOGIN_SEARCH_SIZE_LIMIT);
        if (matches.truncated()) {
            throw new LdapDirectoryException(
                    LdapErrorCodes.USER_NOT_UNIQUE,
                    "ldap user search matched more than one directory entry");
        }
        if (matches.entries().isEmpty()) {
            throw new LdapAuthenticationException();
        }
        if (matches.entries().size() > 1) {
            throw new LdapDirectoryException(
                    LdapErrorCodes.USER_NOT_UNIQUE,
                    "ldap user search matched more than one directory entry");
        }
        SearchResultEntry entry = matches.entries().getFirst();
        bind(entry.getDN(), password);
        return mapper.toProfile(entry);
    }

    private void bind(String userDn, String password) {
        try {
            connectionFactory.bindUser(userDn, password);
        } catch (LDAPException e) {
            if (isCredentialRejection(e.getResultCode())) {
                throw new LdapAuthenticationException();
            }
            throw new LdapDirectoryException(
                    LdapErrorCodes.CONNECTION_FAILED,
                    "ldap user bind failed: " + e.getResultCode(),
                    e);
        }
    }

    private static boolean isCredentialRejection(ResultCode resultCode) {
        return resultCode == ResultCode.INVALID_CREDENTIALS
                || resultCode == ResultCode.NO_SUCH_OBJECT
                || resultCode == ResultCode.INVALID_DN_SYNTAX
                || resultCode == ResultCode.UNWILLING_TO_PERFORM;
    }
}