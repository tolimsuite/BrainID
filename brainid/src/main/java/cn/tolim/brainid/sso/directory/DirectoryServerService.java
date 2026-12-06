package cn.tolim.brainid.sso.directory;

import com.unboundid.ldap.listener.InMemoryDirectoryServer;
import com.unboundid.ldap.listener.InMemoryDirectoryServerConfig;
import com.unboundid.ldap.listener.InMemoryListenerConfig;
import com.unboundid.ldap.sdk.DN;
import com.unboundid.ldap.sdk.Entry;
import com.unboundid.ldap.sdk.LDAPException;
import com.unboundid.ldap.sdk.OperationType;
import com.unboundid.ldap.sdk.SearchResultEntry;
import com.unboundid.ldap.sdk.SearchScope;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import javax.net.ssl.SSLContext;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;

@Service
@ConditionalOnProperty(prefix = "brainid.directory", name = "enabled", havingValue = "true")
public class DirectoryServerService {

    private static final Logger LOGGER = LoggerFactory.getLogger(DirectoryServerService.class);

    private final DirectorySnapshotLoader snapshotLoader;
    private final DirectoryStatusService statusService;
    private final DirectoryEntryMapper entryMapper;
    private final InMemoryDirectoryServer server;
    private final ScheduledExecutorService scheduler;
    private final String baseDn;
    private final String instId;
    private final String bindAddress;
    private final int port;
    private final int refreshSeconds;

    public DirectoryServerService(
            DirectorySnapshotLoader snapshotLoader,
            DirectoryStatusService statusService,
            DirectoryDataGateway directoryDataGateway,
            DirectoryTlsProperties tlsProperties,
            @Qualifier("passwordEncoder") PasswordEncoder passwordEncoder,
            Environment environment,
            @Value("${brainid.directory.bind-address:127.0.0.1}") String bindAddress,
            @Value("${brainid.directory.inst-id:}") String instId,
            @Value("${brainid.directory.port:1389}") int port,
            @Value("${brainid.directory.base-dn:dc=brainid,dc=local}") String baseDn,
            @Value("${brainid.directory.refresh-seconds:60}") int refreshSeconds) {
        if (refreshSeconds < 1) {
            throw new IllegalArgumentException(
                    "brainid.directory.refresh-seconds must be positive; got " + refreshSeconds);
        }
        if (instId == null || instId.isBlank()) {
            throw new IllegalStateException(
                    "brainid.directory.inst-id is required when brainid.directory.enabled=true;"
                            + " the directory serves a single institution");
        }
        this.snapshotLoader = snapshotLoader;
        this.statusService = statusService;
        this.entryMapper = new DirectoryEntryMapper(baseDn);
        DirectoryMutationService mutationService =
                new DirectoryMutationService(entryMapper, directoryDataGateway);
        this.server = createServer(baseDn, bindAddress, port, passwordEncoder,
                additionalBindAccounts(environment),
                new DirectoryWriteInterceptor(mutationService, this::refreshNow), tlsProperties);
        this.baseDn = baseDn;
        this.instId = instId;
        this.bindAddress = bindAddress;
        this.port = port;
        this.refreshSeconds = refreshSeconds;
        this.scheduler = Executors.newSingleThreadScheduledExecutor(refreshThreadFactory());
    }

    @PostConstruct
    void start() {
        refreshNow();
        try {
            server.startListening();
        } catch (LDAPException exception) {
            throw new IllegalStateException(
                    "Directory server could not listen on " + bindAddress + ':' + port, exception);
        }
        scheduler.scheduleWithFixedDelay(
                () -> scheduler.execute(this::refreshNow),
                refreshSeconds, refreshSeconds, TimeUnit.SECONDS);
        LOGGER.info("Directory server serving {} of institution {} on {}:{}", baseDn, instId,
                bindAddress, port);
    }

    public synchronized void refreshNow() {
        DirectoryEntries entries = entryMapper.map(snapshotLoader.load(instId));
        try {
            DirectoryRefresh.Plan plan = DirectoryRefresh.plan(entries.allEntries(), existing());
            for (Entry entry : plan.toAdd()) {
                server.add(entry);
            }
            for (DirectoryRefresh.Change change : plan.toModify()) {
                server.modify(change.dn().toString(), change.modifications());
            }
            for (DN dn : plan.toDelete()) {
                server.delete(dn.toString());
            }
        } catch (LDAPException exception) {
            throw new IllegalStateException("Directory snapshot could not be applied", exception);
        }
        statusService.refreshed(entries.userEntries().size(), entries.groupEntries().size(),
                Instant.now());
    }

    @PreDestroy
    void stop() {
        scheduler.shutdownNow();
        server.close();
    }

    private List<SearchResultEntry> existing() throws LDAPException {
        if (server.getEntry(baseDn) == null) {
            return List.of();
        }
        return server.search(baseDn, SearchScope.SUB, "(objectClass=*)", "*")
                .getSearchEntries();
    }

    private InMemoryDirectoryServer createServer(String baseDn, String bindAddress, int port,
                                                 PasswordEncoder passwordEncoder,
                                                 Map<String, String> bindAccounts,
                                                 DirectoryWriteInterceptor writeInterceptor,
                                                 DirectoryTlsProperties tlsProperties) {
        try {
            InMemoryDirectoryServerConfig config = new InMemoryDirectoryServerConfig(baseDn);
            config.setListenerConfigs(listeners(bindAddress, port, tlsProperties));
            config.setPasswordEncoders(new BrainIdLdapPasswordEncoder(passwordEncoder));
            config.setAllowedOperationTypes(OperationType.BIND, OperationType.SEARCH,
                    OperationType.ADD, OperationType.MODIFY, OperationType.DELETE,
                    OperationType.MODIFY_DN, OperationType.EXTENDED);
            config.setAuthenticationRequiredOperationTypes(OperationType.SEARCH,
                    OperationType.ADD, OperationType.MODIFY, OperationType.DELETE,
                    OperationType.MODIFY_DN, OperationType.EXTENDED);
            config.addInMemoryOperationInterceptor(writeInterceptor);
            for (Map.Entry<String, String> account : bindAccounts.entrySet()) {
                config.addAdditionalBindCredentials(account.getKey(), account.getValue());
            }
            // Schema checking would reject group entries without members and custom attributes.
            config.setSchema(null);
            return new InMemoryDirectoryServer(config);
        } catch (LDAPException | UnknownHostException exception) {
            throw new IllegalStateException(
                    "Directory server configuration is invalid for base DN " + baseDn, exception);
        }
    }

    private static InMemoryListenerConfig[] listeners(String bindAddress, int port,
                                                      DirectoryTlsProperties tlsProperties)
            throws LDAPException, UnknownHostException {
        InetAddress address = InetAddress.getByName(bindAddress);
        if (!tlsProperties.enabled()) {
            return new InMemoryListenerConfig[]{InMemoryListenerConfig.createLDAPConfig(
                    "brainid-directory", address, port, null)};
        }
        SSLContext tlsContext = DirectoryTlsContext.create(tlsProperties);
        List<InMemoryListenerConfig> listeners = new ArrayList<>(2);
        listeners.add(InMemoryListenerConfig.createLDAPConfig("brainid-directory", address, port,
                tlsProperties.startTls() ? tlsContext.getSocketFactory() : null));
        listeners.add(InMemoryListenerConfig.createLDAPSConfig("brainid-directory-ldaps", address,
                tlsProperties.port(), tlsContext.getServerSocketFactory(), null));
        return listeners.toArray(new InMemoryListenerConfig[0]);
    }

    private static Map<String, String> additionalBindAccounts(Environment environment) {
        return Binder.get(environment)
                .bind("brainid.directory.bind-accounts",
                        Bindable.mapOf(String.class, String.class))
                .orElseGet(Map::of);
    }

    private ThreadFactory refreshThreadFactory() {
        return runnable -> {
            Thread thread = new Thread(runnable, "brainid-directory-refresh");
            thread.setDaemon(true);
            thread.setUncaughtExceptionHandler((failedThread, failure) -> LOGGER.error(
                    "Directory refresh failed; the previous entries stay in service", failure));
            return thread;
        };
    }
}