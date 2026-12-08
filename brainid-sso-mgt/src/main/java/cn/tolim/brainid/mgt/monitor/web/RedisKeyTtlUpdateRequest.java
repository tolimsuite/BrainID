package cn.tolim.brainid.mgt.monitor.web;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RedisKeyTtlUpdateRequest(
        @NotBlank @Size(max = 512) String key,
        @NotNull @Min(-1) Long ttlSeconds) {
}