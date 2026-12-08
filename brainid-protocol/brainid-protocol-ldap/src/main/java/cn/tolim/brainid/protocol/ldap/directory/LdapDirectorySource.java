package cn.tolim.brainid.protocol.ldap.directory;

import java.util.Arrays;
import java.util.List;

import cn.tolim.brainid.protocol.ldap.config.LdapProperties;
import cn.tolim.brainid.protocol.ldap.error.LdapDirectoryException;
import cn.tolim.brainid.protocol.ldap.error.LdapErrorCodes;
import cn.tolim.brainid.protocol.ldap.model.LdapSearchPage;
import cn.tolim.brainid.synchronizer.core.model.DirectoryPage;
import cn.tolim.brainid.synchronizer.core.model.DirectoryUser;
import cn.tolim.brainid.synchronizer.core.source.DirectorySource;
import com.unboundid.ldap.sdk.Filter;

public final class LdapDirectorySource implements DirectorySource {

    private final LdapProperties properties;
    private final LdapDirectoryClient client;
    private final LdapEntryMapper mapper;

    public LdapDirectorySource(LdapProperties properties, LdapDirectoryClient client) {
        this.properties = properties;
        this.client = client;
        this.mapper = new LdapEntryMapper(properties);
    }

    @Override
    public String provider() {
        return LdapEntryMapper.PROVIDER;
    }

    @Override
    public DirectoryPage fetch(String cursor) {
        byte[] requestCookie = LdapPageCursor.decode(cursor);
        Filter filter = LdapFilters.directoryFilter(properties.userSearchFilter());
        LdapSearchPage page = client.searchPage(
                filter, mapper.requestedAttributeNames(), properties.pageSize(), requestCookie);
        List<DirectoryUser> users = page.entries().stream()
                .map(mapper::toDirectoryUser)
                .toList();
        return new DirectoryPage(users, nextCursor(requestCookie, page.nextCookie()));
    }

    private static String nextCursor(byte[] requestCookie, byte[] responseCookie) {
        if (responseCookie == null) {
            return null;
        }
        if (requestCookie != null && Arrays.equals(requestCookie, responseCookie)) {
            throw new LdapDirectoryException(
                    LdapErrorCodes.PAGE_CURSOR_REPEATED,
                    "ldap server returned the same paged-results cookie without advancing");
        }
        return LdapPageCursor.encode(responseCookie);
    }
}