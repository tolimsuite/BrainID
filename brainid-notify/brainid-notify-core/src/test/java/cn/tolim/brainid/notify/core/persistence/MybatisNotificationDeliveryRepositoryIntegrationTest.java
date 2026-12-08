package cn.tolim.brainid.notify.core.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;

import cn.tolim.brainid.notify.core.Notification;
import cn.tolim.brainid.notify.core.NotificationChannel;
import cn.tolim.brainid.notify.core.model.DeliveryStatus;
import cn.tolim.brainid.notify.core.model.NotificationDelivery;
import cn.tolim.brainid.notify.core.model.NotificationDeliveryDraft;
import cn.tolim.brainid.notify.core.model.StoredNotification;
import cn.tolim.brainid.notify.core.support.PostgresNotifyTestSupport;
import org.junit.jupiter.api.Test;

class MybatisNotificationDeliveryRepositoryIntegrationTest extends PostgresNotifyTestSupport {

    private static final Instant NOW = Instant.parse("2026-01-15T00:00:00Z");

    @Test
    void appendsAndRoundTripsRetryingDelivery() {
        StoredNotification notification = saveNotification();

        NotificationDelivery delivery = appendRetrying(notification, 1, "smtp unavailable", NOW.minusSeconds(60));

        assertThat(delivery.id()).isPositive();
        assertThat(delivery.notificationId()).isEqualTo(notification.id());
        assertThat(delivery.channel()).isEqualTo(NotificationChannel.EMAIL);
        assertThat(delivery.recipient()).isEqualTo("user@example.com");
        assertThat(delivery.status()).isEqualTo(DeliveryStatus.RETRYING);
        assertThat(delivery.attempts()).isEqualTo(1);
        assertThat(delivery.lastError()).isEqualTo("smtp unavailable");
        assertThat(delivery.nextAttemptAt()).isEqualTo(NOW.minusSeconds(60));
        assertThat(delivery.createdAt()).isEqualTo(NOW);
        assertThat(delivery.updatedAt()).isEqualTo(NOW);
    }

    @Test
    void findsOnlyDueRetryingDeliveriesBelowAttemptCeiling() {
        StoredNotification notification = saveNotification();
        NotificationDelivery due = appendRetrying(notification, 1, "smtp unavailable", NOW.minusSeconds(60));
        appendRetrying(notification, 1, "smtp unavailable", NOW.plusSeconds(60));
        appendRetrying(notification, 3, "smtp unavailable", NOW.minusSeconds(60));
        deliveryRepository.append(new NotificationDeliveryDraft(
                notification.id(), NotificationChannel.EMAIL, notification.recipient(),
                DeliveryStatus.SUCCESS, 1, null, null, NOW));

        List<NotificationDelivery> found = deliveryRepository.findDue(NOW, 3);

        assertThat(found).extracting(NotificationDelivery::id).containsExactly(due.id());
    }

    @Test
    void ordersDueDeliveriesByNextAttemptAt() {
        StoredNotification notification = saveNotification();
        NotificationDelivery later = appendRetrying(notification, 1, "smtp unavailable", NOW.minusSeconds(30));
        NotificationDelivery earlier = appendRetrying(notification, 1, "smtp unavailable", NOW.minusSeconds(90));

        List<NotificationDelivery> found = deliveryRepository.findDue(NOW, 3);

        assertThat(found).extracting(NotificationDelivery::id).containsExactly(earlier.id(), later.id());
    }

    @Test
    void updatesDeliveryStateAndClearsRetryFieldsOnSuccess() {
        StoredNotification notification = saveNotification();
        NotificationDelivery delivery = appendRetrying(notification, 1, "smtp unavailable", NOW.minusSeconds(60));
        Instant updatedAt = NOW.plusSeconds(120);

        deliveryRepository.update(
                delivery.withAttemptResult(DeliveryStatus.SUCCESS, 2, null, null, updatedAt));

        NotificationDeliveryEntity entity =
                session.getMapper(NotificationDeliveryMapper.class).selectById(delivery.id());
        assertThat(entity.getStatus()).isEqualTo(DeliveryStatus.SUCCESS.name());
        assertThat(entity.getAttempts()).isEqualTo(2);
        assertThat(entity.getLastError()).isNull();
        assertThat(entity.getNextAttemptAt()).isNull();
        assertThat(entity.getUpdatedAt()).isEqualTo(updatedAt);
        assertThat(deliveryRepository.findDue(NOW.plusSeconds(600), 5)).isEmpty();
    }

    private StoredNotification saveNotification() {
        return notificationRepository.save(
                new Notification(NotificationChannel.EMAIL, "user@example.com", "Welcome", "Hello there"));
    }

    private NotificationDelivery appendRetrying(
            StoredNotification notification, int attempts, String lastError, Instant nextAttemptAt) {
        return deliveryRepository.append(new NotificationDeliveryDraft(
                notification.id(),
                notification.channel(),
                notification.recipient(),
                DeliveryStatus.RETRYING,
                attempts,
                lastError,
                nextAttemptAt,
                NOW));
    }
}