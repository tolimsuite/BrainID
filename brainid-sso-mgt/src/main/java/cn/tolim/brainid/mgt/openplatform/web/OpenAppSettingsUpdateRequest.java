package cn.tolim.brainid.mgt.openplatform.web;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record OpenAppSettingsUpdateRequest(
        @NotNull Boolean showInPlatformCenter,
        @NotNull @Min(1) @Max(1000) Integer applicationQuota,
        @NotNull Boolean qualificationRequired,
        @Size(max = 500) String qualificationPrompt,
        @NotNull String reviewPolicy,
        @Size(max = 500) String rejectionMessage,
        @NotNull String refreshTokenStrategy,
        @NotNull @Min(60) @Max(31_536_000) Integer accessTokenTtlSeconds,
        @NotNull @Min(60) @Max(31_536_000) Integer refreshTokenTtlSeconds,
        @NotNull @Min(60) @Max(31_536_000) Integer clientTokenTtlSeconds,
        @NotNull @Min(60) @Max(31_536_000) Integer lowerClientTokenTtlSeconds) {
}