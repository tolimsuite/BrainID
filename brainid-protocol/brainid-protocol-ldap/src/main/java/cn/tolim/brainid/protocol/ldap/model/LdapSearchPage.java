package cn.tolim.brainid.protocol.ldap.model;

import java.util.List;

import com.unboundid.ldap.sdk.SearchResultEntry;

public record LdapSearchPage(List<SearchResultEntry> entries, byte[] nextCookie) {

    public LdapSearchPage {
        entries = List.copyOf(entries);
        nextCookie = nextCookie == null || nextCookie.length == 0 ? null : nextCookie.clone();
    }

    @Override
    public byte[] nextCookie() {
        return nextCookie == null ? null : nextCookie.clone();
    }
}