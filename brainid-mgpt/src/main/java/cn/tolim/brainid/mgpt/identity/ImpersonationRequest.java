package cn.tolim.brainid.mgpt.identity;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ImpersonationRequest(
        @NotBlank @Size(max = 500) String reason,
        @Min(10) @Max(300) Integer ttlSeconds) {
}