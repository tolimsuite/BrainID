package cn.tolim.brainid.mgt.integration.web;

import java.util.List;

public record PlatformLoginSettingsUpdateRequest(
        List<String> enabledProviders,
        List<String> providerOrder) {
}