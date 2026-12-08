package cn.tolim.brainid.notify.core.model;

import java.time.Instant;

import cn.tolim.brainid.notify.core.NotificationChannel;

public record NotificationDelivery(
        long id,
        long notificationId,
        NotificationChannel channel,
        String recipient,
        DeliveryStatus status,
        int attempts,
        String lastError,
        Instant nextAttemptAt,
        Instant createdAt,
        Instant updatedAt) {

    public NotificationDelivery {
        if (id <= 0) {
            throw new IllegalArgumentException("id must be positive");
        }
        if (notificationId <= 0) {
            throw new IllegalArgumentException("notificationId must be positive");
        }
        DeliveryInvariants.validate(channel, recipient, status, attempts, lastError, nextAttemptAt);
        if (createdAt == null) {
            throw new IllegalArgumentException("createdAt must not be null");
        }
        if (updatedAt == null) {
            throw new IllegalArgumentException("updatedAt must not be null");
        }
    }

    public NotificationDelivery withAttemptResult(
            DeliveryStatus status, int attempts, String lastError, Instant nextAttemptAt, Instant updatedAt) {
        return new NotificationDelivery(
                id, notificationId, channel, recipient, status, attempts, lastError, nextAttemptAt, createdAt, updatedAt);
    }
}