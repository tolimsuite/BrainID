package cn.tolim.brainid.protocol.ldap.directory;

import java.util.List;

import cn.tolim.brainid.protocol.ldap.model.LdapSearchEntries;
import cn.tolim.brainid.protocol.ldap.model.LdapSearchPage;
import com.unboundid.ldap.sdk.Filter;

public interface LdapDirectoryClient {

    // The size limit caps the entries read; exceeding it reports a truncated result instead of an error.
    LdapSearchEntries search(Filter filter, List<String> attributes, int sizeLimit);

    // A null cookie requests the first page.
    LdapSearchPage searchPage(Filter filter, List<String> attributes, int pageSize, byte[] cookie);
}