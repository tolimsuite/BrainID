package cn.tolim.brainid.protocol.ldap.directory;

import java.util.List;

import cn.tolim.brainid.protocol.ldap.connection.LdapConnectionFactory;
import cn.tolim.brainid.protocol.ldap.error.LdapDirectoryException;
import cn.tolim.brainid.protocol.ldap.error.LdapErrorCodes;
import cn.tolim.brainid.protocol.ldap.model.LdapSearchEntries;
import cn.tolim.brainid.protocol.ldap.model.LdapSearchPage;
import com.unboundid.asn1.ASN1OctetString;
import com.unboundid.ldap.sdk.Filter;
import com.unboundid.ldap.sdk.LDAPConnection;
import com.unboundid.ldap.sdk.LDAPConnectionPool;
import com.unboundid.ldap.sdk.LDAPException;
import com.unboundid.ldap.sdk.ResultCode;
import com.unboundid.ldap.sdk.SearchRequest;
import com.unboundid.ldap.sdk.SearchResult;
import com.unboundid.ldap.sdk.SearchScope;
import com.unboundid.ldap.sdk.controls.SimplePagedResultsControl;

public final class SdkLdapDirectoryClient implements LdapDirectoryClient {

    private final LdapConnectionFactory connectionFactory;
    private final String baseDn;

    public SdkLdapDirectoryClient(LdapConnectionFactory connectionFactory, String baseDn) {
        this.connectionFactory = connectionFactory;
        this.baseDn = baseDn;
    }

    @Override
    public LdapSearchEntries search(Filter filter, List<String> attributes, int sizeLimit) {
        SearchRequest request = new SearchRequest(
                baseDn, SearchScope.SUB, filter, attributes.toArray(String[]::new));
        request.setSizeLimit(sizeLimit);
        LDAPConnectionPool pool = connectionFactory.pool();
        LDAPConnection connection = leaseConnection(pool);
        try {
            SearchResult result = connection.search(request);
            return new LdapSearchEntries(result.getSearchEntries(), false);
        } catch (LDAPException e) {
            if (e.getResultCode() == ResultCode.SIZE_LIMIT_EXCEEDED) {
                return new LdapSearchEntries(List.of(), true);
            }
            throw searchFailure(e);
        } finally {
            pool.releaseConnection(connection);
        }
    }

    @Override
    public LdapSearchPage searchPage(Filter filter, List<String> attributes, int pageSize, byte[] cookie) {
        SimplePagedResultsControl requestControl = new SimplePagedResultsControl(
                pageSize, cookie == null ? null : new ASN1OctetString(cookie), true);
        SearchRequest request = new SearchRequest(
                baseDn, SearchScope.SUB, filter, attributes.toArray(String[]::new));
        request.setControls(requestControl);
        LDAPConnectionPool pool = connectionFactory.pool();
        LDAPConnection connection = leaseConnection(pool);
        try {
            SearchResult result = connection.search(request);
            SimplePagedResultsControl responseControl = SimplePagedResultsControl.get(result);
            if (responseControl == null) {
                throw new LdapDirectoryException(
                        LdapErrorCodes.PAGE_UNSUPPORTED,
                        "ldap server did not return a paged-results response control");
            }
            byte[] nextCookie = responseControl.moreResultsToReturn()
                    ? responseControl.getCookie().getValue()
                    : null;
            return new LdapSearchPage(result.getSearchEntries(), nextCookie);
        } catch (LDAPException e) {
            throw searchFailure(e);
        } finally {
            pool.releaseConnection(connection);
        }
    }

    private static LDAPConnection leaseConnection(LDAPConnectionPool pool) {
        try {
            return pool.getConnection();
        } catch (LDAPException e) {
            throw new LdapDirectoryException(
                    LdapErrorCodes.CONNECTION_FAILED,
                    "ldap connection could not be acquired: " + e.getResultCode(),
                    e);
        }
    }

    private static LdapDirectoryException searchFailure(LDAPException e) {
        return new LdapDirectoryException(
                LdapErrorCodes.SEARCH_FAILED, "ldap search failed: " + e.getResultCode(), e);
    }
}