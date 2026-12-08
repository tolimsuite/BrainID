package cn.tolim.brainid.core.tenant.domain;

import java.time.Instant;

public record TenantMember(
        long id,
        long tenantId,
        long accountId,
        TenantMemberStatus status,
        int version,
        Instant createdAt,
        Instant updatedAt) {
}