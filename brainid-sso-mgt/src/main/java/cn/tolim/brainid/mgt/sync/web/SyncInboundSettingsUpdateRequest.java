package cn.tolim.brainid.mgt.sync.web;

import java.util.List;

public record SyncInboundSettingsUpdateRequest(
        Boolean enabled,
        List<String> allowedIps,
        Boolean decryptEnabled,
        String sm4Key,
        String signKey,
        Integer timeSkewSeconds) {
}