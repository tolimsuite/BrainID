package cn.tolim.brainid.protocol.ldap.connection;

import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.net.SocketFactory;
import javax.net.ssl.SSLContext;

import cn.tolim.brainid.protocol.ldap.config.LdapProperties;
import cn.tolim.brainid.protocol.ldap.error.LdapDirectoryException;
import cn.tolim.brainid.protocol.ldap.error.LdapErrorCodes;
import cn.tolim.brainid.protocol.ldap.model.LdapServerAddress;
import com.unboundid.ldap.sdk.BindRequest;
import com.unboundid.ldap.sdk.FailoverServerSet;
import com.unboundid.ldap.sdk.LDAPConnectionOptions;
import com.unboundid.ldap.sdk.LDAPConnectionPool;
import com.unboundid.ldap.sdk.LDAPException;
import com.unboundid.ldap.sdk.PostConnectProcessor;
import com.unboundid.ldap.sdk.ServerSet;
import com.unboundid.ldap.sdk.SimpleBindRequest;
import com.unboundid.ldap.sdk.SingleServerSet;
import com.unboundid.ldap.sdk.StartTLSPostConnectProcessor;
import com.unboundid.util.ssl.HostNameSSLSocketVerifier;
import com.unboundid.util.ssl.SSLUtil;
import com.unboundid.util.ssl.TrustStoreTrustManager;

public final class LdapConnectionFactory implements AutoCloseable {

    private static final int INITIAL_CONNECTIONS = 1;

    private final LdapProperties properties;
    private volatile LDAPConnectionPool pool;
    private boolean closed;

    public LdapConnectionFactory(LdapProperties properties) {
        this.properties = properties;
    }

    public LDAPConnectionPool pool() {
        LDAPConnectionPool current = pool;
        if (current == null) {
            synchronized (this) {
                current = pool;
                if (current == null) {
                    if (closed) {
                        throw new IllegalStateException("ldap connection factory is closed");
                    }
                    current = createPool();
                    pool = current;
                }
            }
        }
        return current;
    }

    public void bindUser(String bindDn, String password) throws LDAPException {
        pool().bindAndRevertAuthentication(bindDn, password);
    }

    @Override
    public void close() {
        LDAPConnectionPool current;
        synchronized (this) {
            closed = true;
            current = pool;
            pool = null;
        }
        if (current != null) {
            current.close();
        }
    }

    private LDAPConnectionPool createPool() {
        List<LdapServerAddress> addresses = properties.serverAddresses();
        boolean tls = properties.startTls() || addresses.stream().anyMatch(LdapServerAddress::useSsl);
        SSLContext sslContext = tls ? sslContext(properties) : null;
        LDAPConnectionOptions options = connectionOptions(tls);
        BindRequest serviceBindRequest =
                new SimpleBindRequest(properties.bindDn(), properties.bindPassword());
        List<ServerSet> serverSets = new ArrayList<>();
        for (LdapServerAddress address : addresses) {
            SocketFactory socketFactory = address.useSsl() ? sslContext.getSocketFactory() : null;
            PostConnectProcessor postConnectProcessor =
                    properties.startTls() ? new StartTLSPostConnectProcessor(sslContext) : null;
            serverSets.add(new SingleServerSet(
                    address.host(),
                    address.port(),
                    socketFactory,
                    options,
                    serviceBindRequest,
                    postConnectProcessor));
        }
        ServerSet serverSet = serverSets.size() == 1
                ? serverSets.getFirst()
                : new FailoverServerSet(serverSets);
        try {
            return new LDAPConnectionPool(
                    serverSet, serviceBindRequest, INITIAL_CONNECTIONS, properties.poolSize());
        } catch (LDAPException e) {
            throw new LdapDirectoryException(
                    LdapErrorCodes.CONNECTION_FAILED,
                    "ldap connection pool could not be established: " + e.getResultCode(),
                    e);
        }
    }

    private static SSLContext sslContext(LdapProperties properties) {
        try {
            if (properties.trustStore() == null) {
                return new SSLUtil().createSSLContext();
            }
            char[] password = properties.trustStorePassword() == null
                    ? new char[0]
                    : properties.trustStorePassword().toCharArray();
            try {
                TrustStoreTrustManager trustManager = new TrustStoreTrustManager(
                        properties.trustStore(), password, properties.trustStoreType(), true);
                return new SSLUtil(trustManager).createSSLContext();
            } finally {
                Arrays.fill(password, '\0');
            }
        } catch (GeneralSecurityException | RuntimeException e) {
            throw new LdapDirectoryException(
                    LdapErrorCodes.TLS_CONFIGURATION_FAILED,
                    "the ldap TLS context could not be initialized",
                    e);
        }
    }

    private LDAPConnectionOptions connectionOptions(boolean tls) {
        LDAPConnectionOptions options = new LDAPConnectionOptions();
        options.setConnectTimeoutMillis(Math.toIntExact(properties.connectTimeout().toMillis()));
        options.setResponseTimeoutMillis(properties.responseTimeout().toMillis());
        // Referral following and password-less DN binds stay disabled regardless of SDK system properties.
        options.setFollowReferrals(false);
        options.setBindWithDNRequiresPassword(true);
        if (tls) {
            // The SDK skips certificate hostname checks by default, so enable them explicitly.
            options.setSSLSocketVerifier(new HostNameSSLSocketVerifier(true));
        }
        return options;
    }
}