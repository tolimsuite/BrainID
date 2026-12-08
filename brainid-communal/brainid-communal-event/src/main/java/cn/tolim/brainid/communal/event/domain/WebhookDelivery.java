package cn.tolim.brainid.communal.event.domain;

import java.time.Instant;

public record WebhookDelivery(
        long id,
        long subscriptionId,
        long eventId,
        WebhookDeliveryStatus status,
        int attempts,
        String lastError,
        Instant nextAttemptAt,
        Instant createdAt,
        Instant updatedAt,
        int version) {

    public WebhookDelivery {
        if (id <= 0) {
            throw new IllegalArgumentException("id must be positive");
        }
        if (subscriptionId <= 0) {
            throw new IllegalArgumentException("subscriptionId must be positive");
        }
        if (eventId <= 0) {
            throw new IllegalArgumentException("eventId must be positive");
        }
        if (status == null) {
            throw new IllegalArgumentException("status must not be null");
        }
        if (attempts < 0) {
            throw new IllegalArgumentException("attempts must not be negative");
        }
        if (status == WebhookDeliveryStatus.RETRYING && nextAttemptAt == null) {
            throw new IllegalArgumentException("nextAttemptAt must be present for a retrying delivery");
        }
        if (status != WebhookDeliveryStatus.RETRYING && nextAttemptAt != null) {
            throw new IllegalArgumentException("nextAttemptAt must be null for a delivery that is not retrying");
        }
        if (status == WebhookDeliveryStatus.SUCCESS && lastError != null) {
            throw new IllegalArgumentException("lastError must be null for a successful delivery");
        }
        if (createdAt == null) {
            throw new IllegalArgumentException("createdAt must not be null");
        }
        if (updatedAt == null) {
            throw new IllegalArgumentException("updatedAt must not be null");
        }
        if (version < 0) {
            throw new IllegalArgumentException("version must not be negative");
        }
    }
}