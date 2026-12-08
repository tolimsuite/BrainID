package cn.tolim.brainid.mgt.tenant.web;

import java.time.Instant;

public record TenantSummary(
        long id,
        String code,
        String name,
        String status,
        long members,
        long orgUnits,
        Instant createdAt) {
}