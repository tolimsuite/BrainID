package cn.tolim.brainid.mgpt.quickaction;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class QuickActionViews {

    private QuickActionViews() {
    }

    public record QuickActionView(
            String id,
            String label,
            String description,
            String icon,
            String target,
            QuickActionType type,
            int sortIndex,
            String createdBy,
            Instant createdDate,
            String modifiedBy,
            Instant modifiedDate) {
    }

    public record QuickActionRequest(
            @NotBlank @Size(max = 100) String label,
            @Size(max = 255) String description,
            @Size(max = 64) @Pattern(regexp = "[A-Za-z0-9_-]*") String icon,
            @NotBlank @Size(max = 500) String target,
            @NotNull QuickActionType type,
            @Min(0) Integer sortIndex) {
    }
}