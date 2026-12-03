package cn.tolim.brainid.mgpt.permission.data;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record DataPolicyFetchQuery(
        @NotBlank
        String appId,
        String dataset,
        @NotNull
        @Min(1)
        Integer page,
        @NotNull
        @Min(1)
        @Max(100)
        Integer size) {
}
