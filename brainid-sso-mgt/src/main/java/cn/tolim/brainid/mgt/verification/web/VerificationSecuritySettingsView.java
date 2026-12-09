package cn.tolim.brainid.mgt.verification.web;

public record VerificationSecuritySettingsView(
        int ipDailyLimit,
        int smsDailyLimit,
        int emailDailyLimit,
        int sendIntervalSeconds,
        int codeTtlSeconds,
        int maxAttempts) {
}