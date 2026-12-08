package cn.tolim.brainid.mgt.tenant.web;

import java.time.Instant;

public record TenantDataSourceTestResult(
        boolean ok,
        String message,
        Instant checkedAt) {
}