package cn.tolim.brainid.mgpt.authorization;

import cn.tolim.brainid.communal.data.authorization.PolicyModelValidator;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class PolicyModelViews {

    private PolicyModelViews() {
    }

    public record PolicyModelView(
            String id,
            String name,
            String modelText,
            int status,
            boolean isDefault,
            String createdBy,
            Instant createdDate,
            String modifiedBy,
            Instant modifiedDate) {
    }

    public record PolicyModelRequest(
            @NotBlank @Size(max = 128) String name,
            @NotBlank @Size(max = PolicyModelValidator.MAX_MODEL_TEXT_LENGTH) String modelText,
            @Min(0) @Max(1) Integer status,
            Boolean isDefault) {
    }

    public record PolicyModelValidationView(String id, boolean valid, String detail) {
    }
}