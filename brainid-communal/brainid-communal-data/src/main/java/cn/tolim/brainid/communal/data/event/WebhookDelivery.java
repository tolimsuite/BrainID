package cn.tolim.brainid.communal.data.event;

import java.time.Instant;

public record WebhookDelivery(
        String id,
        String instId,
        String subscriptionId,
        String eventId,
        DeliveryStatus status,
        int attempts,
        String lastError,
        Instant nextAttempt,
        Instant createdDate,
        Instant deliveredDate) {
}