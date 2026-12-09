package cn.tolim.brainid.mgt.integration.web;

import java.time.Instant;

public record PlatformIntegrationTestResult(
        boolean ok,
        String message,
        Instant checkedAt) {
}