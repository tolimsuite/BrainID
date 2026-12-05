package cn.tolim.brainid.communal.data.notification;

import java.time.Instant;

public record NotificationLog(
        String id,
        String instId,
        NotificationChannel channel,
        String recipient,
        String templateCode,
        String status,
        String error,
        Instant createdDate) {
}