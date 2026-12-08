package cn.tolim.brainid.core.tenant.domain;

import java.time.Instant;

public record OrgUnit(
        long id,
        long tenantId,
        Long parentId,
        String code,
        String name,
        OrgUnitStatus status,
        int version,
        Instant createdAt,
        Instant updatedAt) {
}