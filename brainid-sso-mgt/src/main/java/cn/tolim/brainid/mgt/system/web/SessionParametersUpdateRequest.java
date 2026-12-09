package cn.tolim.brainid.mgt.system.web;

public record SessionParametersUpdateRequest(
        String sessionValidityPreset,
        Integer sessionValiditySeconds,
        Boolean activeTimeoutEnabled,
        String activeTimeoutPreset,
        Integer activeTimeoutSeconds,
        Integer maxLoginCount,
        Integer lockoutWindowHours,
        Integer lockoutMaxAttempts) {
}