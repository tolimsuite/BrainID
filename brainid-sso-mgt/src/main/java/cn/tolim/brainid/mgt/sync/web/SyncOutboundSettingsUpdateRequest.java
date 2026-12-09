package cn.tolim.brainid.mgt.sync.web;

import java.util.List;

public record SyncOutboundSettingsUpdateRequest(
        Boolean enabled,
        String syncUrl,
        List<String> asyncUrls,
        Boolean encryptEnabled,
        String sm4Key,
        String signKey) {
}