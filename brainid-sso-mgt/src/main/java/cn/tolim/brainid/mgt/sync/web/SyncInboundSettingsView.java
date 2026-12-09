package cn.tolim.brainid.mgt.sync.web;

import java.util.List;

public record SyncInboundSettingsView(
        boolean enabled,
        List<String> allowedIps,
        boolean decryptEnabled,
        boolean hasSm4Key,
        boolean hasSignKey,
        int timeSkewSeconds) {
}