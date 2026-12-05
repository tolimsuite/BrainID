package cn.tolim.brainid.communal.data.notification;

import java.time.Instant;

public record NotificationTemplate(
        String id,
        String instId,
        String code,
        NotificationChannel channel,
        String locale,
        String subject,
        String body,
        int status,
        String createdBy,
        Instant createdDate) {
}