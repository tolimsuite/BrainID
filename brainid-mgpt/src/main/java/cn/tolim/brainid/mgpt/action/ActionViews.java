package cn.tolim.brainid.mgpt.action;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class ActionViews {

    private ActionViews() {
    }

    public record ActionView(
            String id,
            String appId,
            String name,
            String hookType,
            String expression,
            String endpoint,
            boolean hasSecret,
            boolean enabled,
            int sortIndex,
            String createdBy,
            Instant createdDate) {
    }

    public record ActionRequest(
            @Size(max = 45) String appId,
            @NotBlank @Size(max = 128) String name,
            @NotBlank @Size(max = 32) String hookType,
            String expression,
            @Size(max = 1024) String endpoint,
            @Size(max = 255) String secret,
            Boolean enabled,
            @Min(0) Integer sortIndex) {
    }

    public record ActionPage(
            int page,
            int size,
            long total,
            List<ActionView> rows) {
    }
}