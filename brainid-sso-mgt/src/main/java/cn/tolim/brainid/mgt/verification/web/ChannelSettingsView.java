package cn.tolim.brainid.mgt.verification.web;

import java.util.List;

public record ChannelSettingsView(
        String channel, String provider, List<ProviderSettingsView> providers) {
}