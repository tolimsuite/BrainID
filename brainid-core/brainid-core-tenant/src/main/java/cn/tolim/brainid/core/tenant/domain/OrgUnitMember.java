package cn.tolim.brainid.core.tenant.domain;

import java.time.Instant;

public record OrgUnitMember(
        long id,
        long orgUnitId,
        long accountId,
        int version,
        Instant createdAt,
        Instant updatedAt) {
}