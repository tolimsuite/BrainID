package cn.tolim.brainid.mgt.tenant.web;

import java.time.Instant;
import java.util.Map;

public record TenantProfileResponse(
        long id,
        String code,
        String name,
        String status,
        Map<String, Object> branding,
        Map<String, Object> settings,
        Map<String, Object> quota,
        int version,
        Instant createdAt,
        Instant updatedAt) {
}