package cn.tolim.brainid.core.tenant.domain;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public record TenantProfile(
        long tenantId,
        Map<String, Object> branding,
        Map<String, Object> settings,
        Map<String, Object> quota,
        int version,
        Instant createdAt,
        Instant updatedAt) {

    public TenantProfile {
        branding = immutable(branding);
        settings = immutable(settings);
        quota = immutable(quota);
    }

    private static Map<String, Object> immutable(Map<String, Object> value) {
        return value == null
                ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(value));
    }
}