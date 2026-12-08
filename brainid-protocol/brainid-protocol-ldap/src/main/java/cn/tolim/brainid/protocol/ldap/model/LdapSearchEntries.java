package cn.tolim.brainid.protocol.ldap.model;

import java.util.List;

import com.unboundid.ldap.sdk.SearchResultEntry;

public record LdapSearchEntries(List<SearchResultEntry> entries, boolean truncated) {

    public LdapSearchEntries {
        entries = List.copyOf(entries);
    }
}