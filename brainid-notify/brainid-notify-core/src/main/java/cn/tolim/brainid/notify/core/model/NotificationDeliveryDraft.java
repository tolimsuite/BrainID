package cn.tolim.brainid.notify.core.model;

import java.time.Instant;

import cn.tolim.brainid.notify.core.NotificationChannel;

public record NotificationDeliveryDraft(
        long notificationId,
        NotificationChannel channel,
        String recipient,
        DeliveryStatus status,
        int attempts,
        String lastError,
        Instant nextAttemptAt,
        Instant createdAt) {

    public NotificationDeliveryDraft {
        if (notificationId <= 0) {
            throw new IllegalArgumentException("notificationId must be positive");
        }
        DeliveryInvariants.validate(channel, recipient, status, attempts, lastError, nextAttemptAt);
        if (createdAt == null) {
            throw new IllegalArgumentException("createdAt must not be null");
        }
    }
}