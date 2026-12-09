package cn.tolim.brainid.mgt.sync.web;

import java.util.List;

public record SyncOutboundSettingsView(
        boolean enabled,
        String syncUrl,
        List<String> asyncUrls,
        boolean encryptEnabled,
        boolean hasSm4Key,
        boolean hasSignKey) {
}