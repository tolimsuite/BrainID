package cn.tolim.brainid.mgt.tenant.service;

import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import javax.sql.DataSource;

import cn.tolim.brainid.audit.event.AuditOutcome;
import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.communal.context.request.RequestContext;
import cn.tolim.brainid.communal.context.scope.RequestContexts;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;
import cn.tolim.brainid.core.tenant.domain.Tenant;
import cn.tolim.brainid.core.tenant.repository.TenantRepository;
import cn.tolim.brainid.mgt.tenant.persistence.TenantDataSourceEntity;
import cn.tolim.brainid.mgt.tenant.persistence.TenantDataSourceMapper;
import cn.tolim.brainid.mgt.tenant.web.TenantDataSourceRoutingResult;
import cn.tolim.brainid.mgt.tenant.web.TenantDataSourceTestResult;
import cn.tolim.brainid.mgt.tenant.web.TenantDataSourceUpsertRequest;
import cn.tolim.brainid.mgt.tenant.web.TenantDataSourceView;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.jdbc.core.JdbcTemplate;

public final class TenantDataSourceService {

    private static final String DATA_KEY = "tenant-data-sources";
    private static final Pattern HOST = Pattern.compile("[A-Za-z0-9.-]{1,255}");
    private static final Pattern DATABASE = Pattern.compile("[A-Za-z0-9_-]{1,128}");
    private static final Pattern SCHEMA = Pattern.compile("[A-Za-z_][A-Za-z0-9_]{0,63}");
    private static final String READY = "ready";
    private static final String DRAFT = "draft";

    private final TenantRepository tenants;
    private final TenantDataSourceMapper mapper;
    private final CryptoFacade crypto;
    private final TenantDataSourceRegistry registry;
    private final TenantDatabaseMigrator migrator;
    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final AuditRecorder audit;

    public TenantDataSourceService(
            TenantRepository tenants,
            TenantDataSourceMapper mapper,
            CryptoFacade crypto,
            TenantDataSourceRegistry registry,
            TenantDatabaseMigrator migrator,
            DataSource dataSource,
            Clock clock,
            AuditRecorder audit) {
        this.tenants = tenants;
        this.mapper = mapper;
        this.crypto = crypto;
        this.registry = registry;
        this.migrator = migrator;
        this.jdbc = new JdbcTemplate(dataSource);
        this.clock = clock;
        this.audit = audit;
    }

    public TenantDataSourceView get(long tenantId) {
        requireTenant(tenantId);
        TenantDataSourceEntity entity = find(tenantId);
        return entity == null ? unconfigured() : toView(entity);
    }

    public TenantDataSourceView upsert(long tenantId, TenantDataSourceUpsertRequest request) {
        requireTenant(tenantId);
        String host = text(request.host());
        String database = text(request.databaseName());
        String schema = text(request.schemaName());
        String username = text(request.username());
        String sslMode = text(request.sslMode());
        validate(host, request.port(), database, schema, sslMode,
                request.poolMax(), request.poolMin(), request.connectTimeoutMs());
        TenantDataSourceEntity entity = find(tenantId);
        String sealed = entity == null ? null : entity.getPasswordSealed();
        String password = text(request.password());
        if (password != null) {
            sealed = crypto.seal(DATA_KEY, password);
        }
        if (sealed == null) {
            throw invalid("password is required for a new data source");
        }
        if (entity == null) {
            entity = new TenantDataSourceEntity();
            entity.setTenantId(tenantId);
        }
        entity.setHost(host);
        entity.setPort(request.port());
        entity.setDatabaseName(database);
        entity.setSchemaName(schema);
        entity.setUsername(username);
        entity.setPasswordSealed(sealed);
        entity.setSslMode(sslMode);
        entity.setPoolMax(request.poolMax());
        entity.setPoolMin(request.poolMin());
        entity.setConnectTimeoutMs(request.connectTimeoutMs());
        entity.setStatus(DRAFT);
        entity.setEnabled(false);
        entity.setSchemaVersion(null);
        entity.setLastCheckedAt(null);
        entity.setLastError(null);
        if (entity.getId() == null) {
            mapper.insert(entity);
        } else if (mapper.updateById(entity) != 1) {
            throw new IllegalStateException("tenant data source was modified concurrently: " + tenantId);
        }
        audit.record("TENANT_DATASOURCE_UPDATED", AuditOutcome.SUCCESS, "tenant", Long.toString(tenantId),
                Map.of("database", database));
        registry.reload();
        return toView(entity);
    }

    public TenantDataSourceTestResult test(long tenantId) {
        TenantDataSourceEntity entity = requireConfigured(tenantId);
        return testConnection(entity);
    }

    public TenantDataSourceView migrate(long tenantId) {
        TenantDataSourceEntity entity = requireConfigured(tenantId);
        TenantDataSourceTestResult tested = testConnection(entity);
        if (!tested.ok()) {
            return toView(entity);
        }
        try {
            String password = crypto.open(entity.getPasswordSealed());
            String version = migrator.migrate(jdbcUrl(entity), entity.getUsername(), password);
            entity.setStatus(READY);
            entity.setSchemaVersion(version);
            entity.setLastError(null);
            entity.setLastCheckedAt(clock.instant());
            mapper.updateById(entity);
            audit.record("TENANT_DATASOURCE_MIGRATED", AuditOutcome.SUCCESS, "tenant",
                    Long.toString(tenantId), Map.of("schemaVersion", version));
            registry.reload();
        } catch (RuntimeException e) {
            entity.setLastError(truncate(e.getMessage()));
            mapper.updateById(entity);
            audit.record("TENANT_DATASOURCE_MIGRATED", AuditOutcome.FAILURE, "tenant",
                    Long.toString(tenantId), Map.of());
        }
        return toView(entity);
    }

    public TenantDataSourceView setEnabled(long tenantId, boolean enabled) {
        TenantDataSourceEntity entity = requireConfigured(tenantId);
        if (enabled && !READY.equals(entity.getStatus())) {
            throw invalid("migrate the tenant database before enabling routing");
        }
        entity.setEnabled(enabled);
        mapper.updateById(entity);
        audit.record("TENANT_DATASOURCE_ROUTING_CHANGED", AuditOutcome.SUCCESS, "tenant",
                Long.toString(tenantId), Map.of("enabled", enabled));
        registry.reload();
        return toView(entity);
    }

    public TenantDataSourceRoutingResult routingCheck(long tenantId) {
        Tenant tenant = requireTenant(tenantId);
        TenantDataSourceEntity entity = requireConfigured(tenantId);
        boolean enabled = entity.isEnabled() && READY.equals(entity.getStatus());
        if (!enabled) {
            return new TenantDataSourceRoutingResult(false, null, entity.getDatabaseName(), false);
        }
        try {
            RequestContext context = RequestContexts.current()
                    .orElseThrow(() -> new IllegalStateException("request context is missing"));
            RequestContext scoped = context.withTenantId(tenant.code().value());
            String routed = RequestContexts.call(scoped, () ->
                    jdbc.queryForObject("SELECT current_database()", String.class));
            return new TenantDataSourceRoutingResult(
                    true, routed, entity.getDatabaseName(), entity.getDatabaseName().equals(routed));
        } catch (Exception e) {
            return new TenantDataSourceRoutingResult(true, null, entity.getDatabaseName(), false);
        }
    }

    private TenantDataSourceTestResult testConnection(TenantDataSourceEntity entity) {
        Instant checkedAt = clock.instant();
        try {
            String password = crypto.open(entity.getPasswordSealed());
            TenantDataSourceConnections.test(jdbcUrl(entity), entity.getUsername(), password);
            entity.setLastCheckedAt(checkedAt);
            entity.setLastError(null);
            mapper.updateById(entity);
            audit.record("TENANT_DATASOURCE_TESTED", AuditOutcome.SUCCESS, "tenant",
                    Long.toString(entity.getTenantId()), Map.of());
            return new TenantDataSourceTestResult(true, "ok", checkedAt);
        } catch (SQLException | RuntimeException e) {
            entity.setLastCheckedAt(checkedAt);
            entity.setLastError(truncate(e.getMessage()));
            mapper.updateById(entity);
            audit.record("TENANT_DATASOURCE_TESTED", AuditOutcome.FAILURE, "tenant",
                    Long.toString(entity.getTenantId()), Map.of());
            return new TenantDataSourceTestResult(false, truncate(e.getMessage()), checkedAt);
        }
    }

    private Tenant requireTenant(long tenantId) {
        return tenants.findById(tenantId)
                .orElseThrow(() -> new NotFoundException("TENANT_NOT_FOUND", "tenant not found: " + tenantId));
    }

    private TenantDataSourceEntity requireConfigured(long tenantId) {
        requireTenant(tenantId);
        TenantDataSourceEntity entity = find(tenantId);
        if (entity == null) {
            throw new NotFoundException("TENANT_DATASOURCE_NOT_FOUND",
                    "tenant data source is not configured: " + tenantId);
        }
        return entity;
    }

    private TenantDataSourceEntity find(long tenantId) {
        return mapper.selectOne(Wrappers.<TenantDataSourceEntity>lambdaQuery()
                .eq(TenantDataSourceEntity::getTenantId, tenantId));
    }

    private static void validate(
            String host, Integer port, String database, String schema, String sslMode,
            int poolMax, int poolMin, int connectTimeoutMs) {
        if (host == null || !HOST.matcher(host).matches()) {
            throw invalid("host must be a hostname or IPv4 address");
        }
        if (port == null || port < 1 || port > 65535) {
            throw invalid("port must be between 1 and 65535");
        }
        if (database == null || !DATABASE.matcher(database).matches()) {
            throw invalid("databaseName must contain letters, digits, '_' or '-'");
        }
        if (schema != null && !SCHEMA.matcher(schema).matches()) {
            throw invalid("schemaName must be a PostgreSQL identifier");
        }
        if (sslMode == null || !TenantDataSourceConnections.SSL_MODES.contains(sslMode.toLowerCase(Locale.ROOT))) {
            throw invalid("sslMode must be one of " + String.join(", ", TenantDataSourceConnections.SSL_MODES));
        }
        if (poolMax < 1 || poolMax > 50) {
            throw invalid("poolMax must be between 1 and 50");
        }
        if (poolMin < 0 || poolMin > poolMax) {
            throw invalid("poolMin must be between 0 and poolMax");
        }
        if (connectTimeoutMs < 1000 || connectTimeoutMs > 60000) {
            throw invalid("connectTimeoutMs must be between 1000 and 60000");
        }
    }

    private static TenantDataSourceView toView(TenantDataSourceEntity entity) {
        return new TenantDataSourceView(
                true,
                entity.getHost(),
                entity.getPort(),
                entity.getDatabaseName(),
                entity.getSchemaName(),
                entity.getUsername(),
                entity.getPasswordSealed() != null,
                entity.getSslMode(),
                entity.getPoolMax(),
                entity.getPoolMin(),
                entity.getConnectTimeoutMs(),
                entity.getStatus(),
                entity.isEnabled(),
                entity.getSchemaVersion(),
                entity.getLastCheckedAt(),
                entity.getLastError(),
                entity.getUpdatedAt());
    }

    private static TenantDataSourceView unconfigured() {
        return new TenantDataSourceView(false, null, null, null, null, null, false,
                "prefer", 10, 1, 5000, DRAFT, false, null, null, null, null);
    }

    private static String jdbcUrl(TenantDataSourceEntity entity) {
        return TenantDataSourceConnections.jdbcUrl(
                entity.getHost(),
                entity.getPort(),
                entity.getDatabaseName(),
                entity.getSchemaName(),
                entity.getConnectTimeoutMs(),
                entity.getSslMode());
    }

    private static String text(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static String truncate(String value) {
        if (value == null) {
            return null;
        }
        return value.length() <= 500 ? value : value.substring(0, 500);
    }

    private static ValidationException invalid(String message) {
        return new ValidationException(WebErrorCodes.INVALID_REQUEST, message);
    }
}