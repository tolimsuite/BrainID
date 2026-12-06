package cn.tolim.brainid.mgpt.identityprovider;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class IdentityProviderViews {

    private static final String HTTP_URL = "^https?://\\S+$";

    private IdentityProviderViews() {
    }

    public record ConfigView(
            String id,
            String type,
            String endpoint,
            boolean apiKeyConfigured,
            int timeoutSeconds,
            int status,
            Instant createdDate,
            Instant modifiedDate) {
    }

    public record ConfigPage(
            int page,
            int size,
            long total,
            List<ConfigView> rows) {
    }

    public record ConfigRequest(
            @NotBlank @Size(max = 1024) @Pattern(regexp = HTTP_URL) String endpoint,
            @Size(max = 255) String apiKey,
            @Min(1) @Max(60) Integer timeoutSeconds,
            @Min(1) @Max(2) Integer status) {
    }
}