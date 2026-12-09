package cn.tolim.brainid.mgt.openplatform.web;

public record OpenAppSettingsView(
        boolean showInPlatformCenter,
        int applicationQuota,
        boolean qualificationRequired,
        String qualificationPrompt,
        String reviewPolicy,
        String rejectionMessage,
        String refreshTokenStrategy,
        int accessTokenTtlSeconds,
        int refreshTokenTtlSeconds,
        int clientTokenTtlSeconds,
        int lowerClientTokenTtlSeconds) {
}