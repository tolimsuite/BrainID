package cn.tolim.brainid.mgt.integration.web;

import java.time.Instant;
import java.util.Map;

public record PlatformIntegrationView(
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