package cn.tolim.brainid.mgt.tenant.web;

import java.time.Instant;

public record TenantIntegrationTestResult(
        boolean ok,
        String message,
        Instant checkedAt) {
}