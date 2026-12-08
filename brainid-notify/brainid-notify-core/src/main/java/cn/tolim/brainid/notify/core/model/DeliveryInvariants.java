package cn.tolim.brainid.notify.core.model;

import java.time.Instant;

import cn.tolim.brainid.notify.core.NotificationChannel;

final class DeliveryInvariants {

    static void validate(
            NotificationChannel channel,
            String recipient,
            DeliveryStatus status,
            int attempts,
            String lastError,
            Instant nextAttemptAt) {
        if (channel == null) {
            throw new IllegalArgumentException("channel must not be null");
        }
        if (recipient == null || recipient.isBlank()) {
            throw new IllegalArgumentException("recipient must not be blank");
        }
        if (status == null) {
            throw new IllegalArgumentException("status must not be null");
        }
        if (attempts < 1) {
            throw new IllegalArgumentException("attempts must be positive");
        }
        if ((status == DeliveryStatus.SUCCESS || status == DeliveryStatus.FAILED) && nextAttemptAt != null) {
            throw new IllegalArgumentException("nextAttemptAt must be null for a finished delivery");
        }
        if (status == DeliveryStatus.RETRYING && nextAttemptAt == null) {
            throw new IllegalArgumentException("nextAttemptAt must be present for a retrying delivery");
        }
        if (status == DeliveryStatus.SUCCESS && lastError != null) {
            throw new IllegalArgumentException("lastError must be null for a successful delivery");
        }
    }

    private DeliveryInvariants() {
    }
}