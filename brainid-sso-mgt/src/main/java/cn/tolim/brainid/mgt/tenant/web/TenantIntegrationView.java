package cn.tolim.brainid.mgt.tenant.web;

import java.time.Instant;
import java.util.Map;

public record TenantIntegrationView(
        String provider,
        String purpose,
        String appId,
        boolean hasSecret,
        String corpId,
        String agentId,
        Map<String, Object> config,
        boolean enabled,
        Instant lastCheckedAt,
        String lastError,
        Instant updatedAt) {
}