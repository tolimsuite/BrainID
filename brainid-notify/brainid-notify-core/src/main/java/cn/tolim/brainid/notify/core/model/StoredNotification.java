package cn.tolim.brainid.notify.core.model;

import java.time.Instant;

import cn.tolim.brainid.notify.core.NotificationChannel;

public record StoredNotification(
        long id,
        NotificationChannel channel,
        String recipient,
        String subject,
        String body,
        NotificationStatus status,
        Instant createdAt,
        Instant sentAt) {

    public StoredNotification {
        if (id <= 0) {
            throw new IllegalArgumentException("id must be positive");
        }
        if (channel == null) {
            throw new IllegalArgumentException("channel must not be null");
        }
        if (recipient == null || recipient.isBlank()) {
            throw new IllegalArgumentException("recipient must not be blank");
        }
        if (body == null || body.isBlank()) {
            throw new IllegalArgumentException("body must not be blank");
        }
        if (status == null) {
            throw new IllegalArgumentException("status must not be null");
        }
        if (createdAt == null) {
            throw new IllegalArgumentException("createdAt must not be null");
        }
        if ((status == NotificationStatus.SENT) != (sentAt != null)) {
            throw new IllegalArgumentException("sentAt must be present exactly when status is SENT");
        }
    }
}