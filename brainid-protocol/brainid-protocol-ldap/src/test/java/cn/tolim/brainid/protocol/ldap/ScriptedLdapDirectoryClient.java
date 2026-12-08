package cn.tolim.brainid.protocol.ldap;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import cn.tolim.brainid.protocol.ldap.directory.LdapDirectoryClient;
import cn.tolim.brainid.protocol.ldap.model.LdapSearchEntries;
import cn.tolim.brainid.protocol.ldap.model.LdapSearchPage;
import com.unboundid.ldap.sdk.Filter;

public final class ScriptedLdapDirectoryClient implements LdapDirectoryClient {

    private final Deque<LdapSearchPage> pages = new ArrayDeque<>();
    private final List<PageCall> pageCalls = new ArrayList<>();
    private final List<SearchCall> searchCalls = new ArrayList<>();
    private LdapSearchEntries searchResult;

    public ScriptedLdapDirectoryClient page(LdapSearchPage page) {
        pages.add(page);
        return this;
    }

    public ScriptedLdapDirectoryClient searchResult(LdapSearchEntries searchResult) {
        this.searchResult = searchResult;
        return this;
    }

    @Override
    public LdapSearchEntries search(Filter filter, List<String> attributes, int sizeLimit) {
        searchCalls.add(new SearchCall(filter, attributes, sizeLimit));
        if (searchResult == null) {
            throw new AssertionError("search result is not scripted");
        }
        return searchResult;
    }

    @Override
    public LdapSearchPage searchPage(Filter filter, List<String> attributes, int pageSize, byte[] cookie) {
        pageCalls.add(new PageCall(filter, attributes, pageSize, cookie));
        if (pages.isEmpty()) {
            throw new AssertionError("page is not scripted");
        }
        return pages.removeFirst();
    }

    public List<SearchCall> searchCalls() {
        return List.copyOf(searchCalls);
    }

    public List<PageCall> pageCalls() {
        return List.copyOf(pageCalls);
    }

    public record SearchCall(Filter filter, List<String> attributes, int sizeLimit) {
    }

    public record PageCall(Filter filter, List<String> attributes, int pageSize, byte[] cookie) {
    }
}