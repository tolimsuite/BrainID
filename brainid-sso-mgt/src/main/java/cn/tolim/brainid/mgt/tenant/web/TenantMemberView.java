package cn.tolim.brainid.mgt.tenant.web;

import java.time.Instant;

public record TenantMemberView(
        long accountId,
        String loginName,
        String displayName,
        String status,
        Instant createdAt) {
}