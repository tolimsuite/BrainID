package cn.tolim.brainid.mgt.tenant.web;

import java.time.Instant;

public record TenantDataSourceView(
        boolean configured,
        String host,
        Integer port,
        String databaseName,
        String schemaName,
        String username,
        boolean hasPassword,
        String sslMode,
        int poolMax,
        int poolMin,
        int connectTimeoutMs,
        String status,
        boolean enabled,
        String schemaVersion,
        Instant lastCheckedAt,
        String lastError,
        Instant updatedAt) {
}