package cn.tolim.brainid.mgt.tenant.service;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import javax.sql.DataSource;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import jakarta.annotation.PreDestroy;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class TenantDataSourceRegistry {

    private static final Logger log = LoggerFactory.getLogger(TenantDataSourceRegistry.class);

    private static final String LOAD_SQL = """
            SELECT t.code AS code,
                   d.host AS host,
                   d.port AS port,
                   d.database_name AS database_name,
                   d.schema_name AS schema_name,
                   d.username AS username,
                   d.password_sealed AS password_sealed,
                   d.ssl_mode AS ssl_mode,
                   d.pool_max AS pool_max,
                   d.pool_min AS pool_min,
                   d.connect_timeout_ms AS connect_timeout_ms,
                   d.enabled AS enabled,
                   d.status AS status
            FROM brainid_tenant_data_sources d
            JOIN brainid_tenants t ON t.id = d.tenant_id
            """;

    private final DataSource controlDataSource;
    private final CryptoFacade crypto;
    private volatile Map<String, PoolEntry> pools = Map.of();
    private volatile Set<String> configuredCodes = Set.of();

    public TenantDataSourceRegistry(DataSource controlDataSource, CryptoFacade crypto) {
        this.controlDataSource = controlDataSource;
        this.crypto = crypto;
    }

    public Optional<DataSource> find(String tenantCode) {
        PoolEntry entry = pools.get(tenantCode);
        return entry == null ? Optional.empty() : Optional.of(entry.pool());
    }

    public boolean isConfigured(String tenantCode) {
        return configuredCodes.contains(tenantCode);
    }

    public synchronized void reload() {
        Map<String, ConnectionDetails> details = new HashMap<>();
        Map<String, Boolean> routable = new HashMap<>();
        try (Connection connection = controlDataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(LOAD_SQL);
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                String code = result.getString("code");
                details.put(code, new ConnectionDetails(
                        result.getString("host"),
                        result.getInt("port"),
                        result.getString("database_name"),
                        result.getString("schema_name"),
                        result.getString("username"),
                        result.getString("password_sealed"),
                        result.getString("ssl_mode"),
                        result.getInt("pool_max"),
                        result.getInt("pool_min"),
                        result.getInt("connect_timeout_ms")));
                routable.put(code, result.getBoolean("enabled") && "ready".equals(result.getString("status")));
            }
        } catch (SQLException e) {
            log.error("failed to load tenant data sources; keeping the current routes", e);
            return;
        }

        Map<String, PoolEntry> current = this.pools;
        Map<String, PoolEntry> next = new HashMap<>();
        for (Map.Entry<String, ConnectionDetails> entry : details.entrySet()) {
            String code = entry.getKey();
            ConnectionDetails config = entry.getValue();
            PoolEntry existing = current.get(code);
            if (!Boolean.TRUE.equals(routable.get(code))) {
                continue;
            }
            if (existing != null && existing.details().equals(config)) {
                next.put(code, existing);
                continue;
            }
            try {
                next.put(code, new PoolEntry(config, createPool(code, config)));
            } catch (RuntimeException e) {
                log.warn("failed to open the tenant data source for tenant={}", code, e);
            }
        }

        this.pools = Map.copyOf(next);
        this.configuredCodes = Set.copyOf(new HashSet<>(details.keySet()));
        current.forEach((code, entry) -> {
            if (!next.containsKey(code)) {
                entry.pool().close();
            }
        });
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        reload();
    }

    @PreDestroy
    public synchronized void close() {
        pools.values().forEach(entry -> entry.pool().close());
        pools = Map.of();
        configuredCodes = Set.of();
    }

    private HikariDataSource createPool(String tenantCode, ConnectionDetails details) {
        HikariConfig config = new HikariConfig();
        config.setPoolName("brainid-tenant-" + tenantCode);
        config.setJdbcUrl(TenantDataSourceConnections.jdbcUrl(
                details.host(), details.port(), details.databaseName(), details.schemaName(),
                details.connectTimeoutMs(), details.sslMode()));
        config.setUsername(details.username());
        config.setPassword(crypto.open(details.passwordSealed()));
        config.setMaximumPoolSize(details.poolMax());
        config.setMinimumIdle(Math.min(details.poolMin(), details.poolMax()));
        config.setConnectionTimeout(details.connectTimeoutMs());
        config.setInitializationFailTimeout(-1);
        return new HikariDataSource(config);
    }

    private record ConnectionDetails(
            String host,
            int port,
            String databaseName,
            String schemaName,
            String username,
            String passwordSealed,
            String sslMode,
            int poolMax,
            int poolMin,
            int connectTimeoutMs) {
    }

    private record PoolEntry(ConnectionDetails details, HikariDataSource pool) {
    }
}