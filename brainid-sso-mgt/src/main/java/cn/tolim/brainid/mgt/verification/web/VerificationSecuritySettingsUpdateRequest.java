package cn.tolim.brainid.mgt.verification.web;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record VerificationSecuritySettingsUpdateRequest(
        @NotNull @Min(1) @Max(10_000) Integer ipDailyLimit,
        @NotNull @Min(1) @Max(10_000) Integer smsDailyLimit,
        @NotNull @Min(1) @Max(10_000) Integer emailDailyLimit,
        @NotNull @Min(1) @Max(3600) Integer sendIntervalSeconds,
        @NotNull @Min(60) @Max(3600) Integer codeTtlSeconds,
        @NotNull @Min(1) @Max(20) Integer maxAttempts) {
}