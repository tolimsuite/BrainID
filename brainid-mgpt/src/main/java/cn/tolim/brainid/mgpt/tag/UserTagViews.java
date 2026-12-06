package cn.tolim.brainid.mgpt.tag;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class UserTagViews {

    private UserTagViews() {
    }

    public record UserTagView(
            String id,
            String name,
            String color,
            int status,
            String createdBy,
            Instant createdDate) {
    }

    public record UserTagRequest(
            @NotBlank @Size(max = 100) String name,
            @Size(max = 32) String color,
            @Min(0) @Max(1) Integer status) {
    }

    public record UserTagAssignmentRequest(
            @NotBlank @Size(max = 45) String tagId) {
    }
}