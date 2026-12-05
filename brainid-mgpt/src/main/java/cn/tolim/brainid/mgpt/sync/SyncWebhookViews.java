package cn.tolim.brainid.mgpt.sync;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class SyncWebhookViews {

    private SyncWebhookViews() {
    }

    public record SyncEventRequest(
            @NotBlank @Size(max = 32) String provider,
            @NotBlank @Size(max = 64) String eventType,
            @Size(max = 2000) String payload) {
    }

    public record SyncEventAccepted(boolean accepted) {
    }

    public record WebhookTokenIssued(String synchronizerId, String token) {
    }

    public record WebhookTokenState(String synchronizerId, boolean configured, String tokenMask) {
    }
}