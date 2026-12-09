package cn.tolim.brainid.mgt.verification.web;

import java.time.Instant;
import java.util.Map;

public record ProviderSettingsView(
        String provider,
        boolean configured,
        boolean hasSecret,
        Map<String, String> config,
        Instant lastCheckedAt,
        String lastError) {
}