package cn.tolim.brainid.notify.core.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import cn.tolim.brainid.notify.core.Notification;
import cn.tolim.brainid.notify.core.NotificationChannel;
import cn.tolim.brainid.notify.core.NotificationService;
import cn.tolim.brainid.notify.core.model.DeliveryStatus;
import cn.tolim.brainid.notify.core.model.NotificationDelivery;
import cn.tolim.brainid.notify.core.model.NotificationDeliveryDraft;
import cn.tolim.brainid.notify.core.model.NotificationStatus;
import cn.tolim.brainid.notify.core.model.RetryReport;
import cn.tolim.brainid.notify.core.model.StoredNotification;
import cn.tolim.brainid.notify.core.persistence.NotificationDeliveryEntity;
import cn.tolim.brainid.notify.core.persistence.NotificationDeliveryMapper;
import cn.tolim.brainid.notify.core.support.PostgresNotifyTestSupport;
import cn.tolim.brainid.notify.core.support.RecordingNotificationSender;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class NotificationRetryServiceIntegrationTest extends PostgresNotifyTestSupport {

    private static final Instant NOW = Instant.parse("2026-03-01T12:00:00Z");
    private static final Duration RETRY_DELAY = Duration.ofMinutes(2);

    private RecordingNotificationSender sender;
    private NotificationRetryService retryService;

    @BeforeEach
    void setUpRetryService() {
        sender = new RecordingNotificationSender(NotificationChannel.EMAIL);
        retryService = new NotificationRetryService(
                notificationRepository, deliveryRepository, new NotificationService(List.of(sender)), RETRY_DELAY);
    }

    @Test
    void deliversDueRetryAndMarksNotificationSent() {
        StoredNotification notification = savePendingNotification();
        NotificationDelivery delivery = appendRetrying(notification, 1, NOW.minusSeconds(30));

        RetryReport report = retryService.retryDue(NOW, 3);

        assertThat(report).isEqualTo(new RetryReport(1, 1, 0, 0));
        assertThat(sender.received()).singleElement().satisfies(sent -> {
            assertThat(sent.channel()).isEqualTo(NotificationChannel.EMAIL);
            assertThat(sent.recipient()).isEqualTo("retry@example.com");
            assertThat(sent.subject()).isEqualTo("Welcome");
            assertThat(sent.body()).isEqualTo("Hello there");
        });
        NotificationDeliveryEntity updated = deliveryEntity(delivery.id());
        assertThat(updated.getStatus()).isEqualTo(DeliveryStatus.SUCCESS.name());
        assertThat(updated.getAttempts()).isEqualTo(2);
        assertThat(updated.getLastError()).isNull();
        assertThat(updated.getNextAttemptAt()).isNull();
        assertThat(updated.getUpdatedAt()).isEqualTo(NOW);
        StoredNotification reloaded = notificationRepository.findById(notification.id()).orElseThrow();
        assertThat(reloaded.status()).isEqualTo(NotificationStatus.SENT);
        assertThat(reloaded.sentAt()).isEqualTo(NOW);
    }

    @Test
    void keepsDeliveryRetryingWhileAttemptsRemain() {
        StoredNotification notification = savePendingNotification();
        NotificationDelivery delivery = appendRetrying(notification, 1, NOW.minusSeconds(30));
        sender.failNext(new IllegalStateException("smtp unavailable"));

        RetryReport report = retryService.retryDue(NOW, 3);

        assertThat(report).isEqualTo(new RetryReport(1, 0, 1, 0));
        NotificationDeliveryEntity updated = deliveryEntity(delivery.id());
        assertThat(updated.getStatus()).isEqualTo(DeliveryStatus.RETRYING.name());
        assertThat(updated.getAttempts()).isEqualTo(2);
        assertThat(updated.getLastError()).isEqualTo("smtp unavailable");
        assertThat(updated.getNextAttemptAt()).isEqualTo(NOW.plus(RETRY_DELAY));
        StoredNotification reloaded = notificationRepository.findById(notification.id()).orElseThrow();
        assertThat(reloaded.status()).isEqualTo(NotificationStatus.PENDING);
    }

    @Test
    void marksDeliveryAndNotificationFailedAtAttemptCeiling() {
        StoredNotification notification = savePendingNotification();
        NotificationDelivery delivery = appendRetrying(notification, 1, NOW.minusSeconds(30));
        sender.failNext(new IllegalStateException("smtp unavailable"));

        RetryReport report = retryService.retryDue(NOW, 2);

        assertThat(report).isEqualTo(new RetryReport(1, 0, 0, 1));
        NotificationDeliveryEntity updated = deliveryEntity(delivery.id());
        assertThat(updated.getStatus()).isEqualTo(DeliveryStatus.FAILED.name());
        assertThat(updated.getAttempts()).isEqualTo(2);
        assertThat(updated.getLastError()).isEqualTo("smtp unavailable");
        assertThat(updated.getNextAttemptAt()).isNull();
        StoredNotification reloaded = notificationRepository.findById(notification.id()).orElseThrow();
        assertThat(reloaded.status()).isEqualTo(NotificationStatus.FAILED);
        assertThat(reloaded.sentAt()).isNull();
    }

    @Test
    void skipsDeliveriesThatAreNotDueYet() {
        StoredNotification notification = savePendingNotification();
        NotificationDelivery delivery = appendRetrying(notification, 1, NOW.plus(RETRY_DELAY));

        RetryReport report = retryService.retryDue(NOW, 3);

        assertThat(report).isEqualTo(new RetryReport(0, 0, 0, 0));
        assertThat(sender.received()).isEmpty();
        NotificationDeliveryEntity unchanged = deliveryEntity(delivery.id());
        assertThat(unchanged.getStatus()).isEqualTo(DeliveryStatus.RETRYING.name());
        assertThat(unchanged.getAttempts()).isEqualTo(1);
    }

    @Test
    void skipsFinishedDeliveries() {
        StoredNotification notification = savePendingNotification();
        deliveryRepository.append(new NotificationDeliveryDraft(
                notification.id(), notification.channel(), notification.recipient(),
                DeliveryStatus.SUCCESS, 1, null, null, NOW.minusSeconds(60)));

        RetryReport report = retryService.retryDue(NOW, 3);

        assertThat(report).isEqualTo(new RetryReport(0, 0, 0, 0));
        assertThat(sender.received()).isEmpty();
    }

    @Test
    void skipsDeliveriesThatReachedTheAttemptCeiling() {
        StoredNotification notification = savePendingNotification();
        NotificationDelivery delivery = appendRetrying(notification, 3, NOW.minusSeconds(30));

        RetryReport report = retryService.retryDue(NOW, 3);

        assertThat(report).isEqualTo(new RetryReport(0, 0, 0, 0));
        assertThat(sender.received()).isEmpty();
        assertThat(deliveryEntity(delivery.id()).getStatus()).isEqualTo(DeliveryStatus.RETRYING.name());
    }

    @Test
    void rejectsInvalidArguments() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> retryService.retryDue(null, 3))
                .withMessage("now must not be null");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> retryService.retryDue(NOW, 0))
                .withMessage("maxAttempts must be positive");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new NotificationRetryService(
                        notificationRepository,
                        deliveryRepository,
                        new NotificationService(List.of(sender)),
                        Duration.ofSeconds(-1)))
                .withMessage("retryDelay must be positive");
    }

    private StoredNotification savePendingNotification() {
        return notificationRepository.save(
                new Notification(NotificationChannel.EMAIL, "retry@example.com", "Welcome", "Hello there"));
    }

    private NotificationDelivery appendRetrying(StoredNotification notification, int attempts, Instant nextAttemptAt) {
        return deliveryRepository.append(new NotificationDeliveryDraft(
                notification.id(),
                notification.channel(),
                notification.recipient(),
                DeliveryStatus.RETRYING,
                attempts,
                "smtp unavailable",
                nextAttemptAt,
                NOW.minusSeconds(120)));
    }

    private NotificationDeliveryEntity deliveryEntity(long id) {
        return session.getMapper(NotificationDeliveryMapper.class).selectById(id);
    }
}