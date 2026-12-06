package cn.tolim.brainid.mgpt.authorization;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class PolicyAdapterViews {

    private PolicyAdapterViews() {
    }

    public record PolicyAdapterView(
            String id,
            String name,
            String type,
            String tableName,
            int status,
            String createdBy,
            Instant createdDate) {
    }

    public record PolicyAdapterRequest(
            @NotBlank @Size(max = 128) String name,
            @NotBlank String type,
            @NotBlank String tableName,
            @Min(0) @Max(1) Integer status) {
    }
}