package cn.tolim.brainid.mgpt.event;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class WebhookViews {

    private WebhookViews() {
    }

    public record WebhookView(
            String id,
            String name,
            String url,
            List<String> eventTypes,
            int status,
            String createdBy,
            Instant createdDate) {
    }

    public record WebhookRequest(
            @NotBlank @Size(max = 128) String name,
            @NotBlank @Size(max = 1024) String url,
            @NotBlank @Size(max = 255) String secret,
            @NotEmpty @Size(max = 32)
            List<@NotBlank @Size(max = 64) @Pattern(regexp = "[A-Za-z0-9_*.-]+") String> eventTypes) {
    }

    public record WebhookTestResult(boolean delivered, int statusCode, String error) {
    }
}