package cn.tolim.brainid.core.tenant.domain;

import java.time.Instant;

public record Tenant(
        long id,
        TenantCode code,
        String name,
        TenantStatus status,
        Instant createdAt,
        Instant updatedAt,
        int version) {
}