package cn.tolim.brainid.mgt.system.web;

public record SessionParametersView(
        String sessionValidityPreset,
        int sessionValiditySeconds,
        boolean activeTimeoutEnabled,
        String activeTimeoutPreset,
        int activeTimeoutSeconds,
        int maxLoginCount,
        int lockoutWindowHours,
        int lockoutMaxAttempts,
        boolean dynamicActiveTimeoutSupported) {
}