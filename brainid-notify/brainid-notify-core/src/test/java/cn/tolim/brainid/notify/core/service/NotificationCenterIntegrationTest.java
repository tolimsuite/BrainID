package cn.tolim.brainid.notify.core.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import cn.tolim.brainid.notify.core.Notification;
import cn.tolim.brainid.notify.core.NotificationChannel;
import cn.tolim.brainid.notify.core.NotificationService;
import cn.tolim.brainid.notify.core.model.DeliveryStatus;
import cn.tolim.brainid.notify.core.model.NotificationDispatchResult;
import cn.tolim.brainid.notify.core.model.NotificationStatus;
import cn.tolim.brainid.notify.core.model.StoredNotification;
import cn.tolim.brainid.notify.core.persistence.NotificationDeliveryEntity;
import cn.tolim.brainid.notify.core.persistence.NotificationDeliveryMapper;
import cn.tolim.brainid.notify.core.support.PostgresNotifyTestSupport;
import cn.tolim.brainid.notify.core.support.RecordingNotificationSender;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class NotificationCenterIntegrationTest extends PostgresNotifyTestSupport {

    private static final Instant NOW = Instant.parse("2026-02-01T09:30:00Z");
    private static final Duration RETRY_DELAY = Duration.ofMinutes(5);
    private static final Notification NOTIFICATION =
            new Notification(NotificationChannel.EMAIL, "center@example.com", "Welcome", "Hello there");

    private RecordingNotificationSender sender;
    private NotificationCenter center;

    @BeforeEach
    void setUpCenter() {
        sender = new RecordingNotificationSender(NotificationChannel.EMAIL);
        center = new NotificationCenter(
                notificationRepository,
                deliveryRepository,
                new NotificationService(List.of(sender)),
                Clock.fixed(NOW, ZoneOffset.UTC),
                RETRY_DELAY);
    }

    @Test
    void marksNotificationSentAndRecordsSuccessfulDelivery() {
        NotificationDispatchResult result = center.dispatch(NOTIFICATION);

        assertThat(result.notification().status()).isEqualTo(NotificationStatus.SENT);
        assertThat(result.notification().sentAt()).isEqualTo(NOW);
        assertThat(result.delivery().status()).isEqualTo(DeliveryStatus.SUCCESS);
        assertThat(result.delivery().attempts()).isEqualTo(1);
        assertThat(result.delivery().lastError()).isNull();
        assertThat(result.delivery().nextAttemptAt()).isNull();
        assertThat(result.delivery().createdAt()).isEqualTo(NOW);
        assertThat(result.delivery().updatedAt()).isEqualTo(NOW);
        assertThat(sender.received()).containsExactly(NOTIFICATION);

        StoredNotification reloaded = notificationRepository.findById(result.notification().id()).orElseThrow();
        assertThat(reloaded.status()).isEqualTo(NotificationStatus.SENT);
        assertThat(reloaded.sentAt()).isEqualTo(NOW);
    }

    @Test
    void recordsRetryingDeliveryWhenSendFails() {
        sender.failNext(new IllegalStateException("smtp unavailable"));

        NotificationDispatchResult result = center.dispatch(NOTIFICATION);

        assertThat(result.notification().status()).isEqualTo(NotificationStatus.PENDING);
        assertThat(result.notification().sentAt()).isNull();
        assertThat(result.delivery().status()).isEqualTo(DeliveryStatus.RETRYING);
        assertThat(result.delivery().attempts()).isEqualTo(1);
        assertThat(result.delivery().lastError()).isEqualTo("smtp unavailable");
        assertThat(result.delivery().nextAttemptAt()).isEqualTo(NOW.plus(RETRY_DELAY));
        assertThat(sender.received()).isEmpty();

        StoredNotification reloaded = notificationRepository.findById(result.notification().id()).orElseThrow();
        assertThat(reloaded.status()).isEqualTo(NotificationStatus.PENDING);
        NotificationDeliveryEntity delivery =
                session.getMapper(NotificationDeliveryMapper.class).selectById(result.delivery().id());
        assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.RETRYING.name());
        assertThat(delivery.getAttempts()).isEqualTo(1);
        assertThat(delivery.getLastError()).isEqualTo("smtp unavailable");
        assertThat(delivery.getNextAttemptAt()).isEqualTo(NOW.plus(RETRY_DELAY));
    }

    @Test
    void inboxReturnsDispatchedNotificationsNewestFirst() {
        StoredNotification first = center.dispatch(NOTIFICATION).notification();
        StoredNotification second = center.dispatch(NOTIFICATION).notification();
        StoredNotification third = center.dispatch(NOTIFICATION).notification();

        List<StoredNotification> inbox = center.inbox("center@example.com", 10);

        assertThat(inbox).extracting(StoredNotification::id)
                .containsExactly(third.id(), second.id(), first.id());
    }

    @Test
    void inboxHonoursLimit() {
        center.dispatch(NOTIFICATION);
        StoredNotification second = center.dispatch(NOTIFICATION).notification();
        StoredNotification third = center.dispatch(NOTIFICATION).notification();

        List<StoredNotification> inbox = center.inbox("center@example.com", 2);

        assertThat(inbox).extracting(StoredNotification::id).containsExactly(third.id(), second.id());
    }

    @Test
    void rejectsInvalidInboxArguments() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> center.inbox(" ", 10))
                .withMessage("recipient must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> center.inbox("center@example.com", 0))
                .withMessage("limit must be positive");
    }

    @Test
    void rejectsNullNotificationAndNonPositiveRetryDelay() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> center.dispatch(null))
                .withMessage("notification must not be null");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new NotificationCenter(
                        notificationRepository,
                        deliveryRepository,
                        new NotificationService(List.of(sender)),
                        Clock.fixed(NOW, ZoneOffset.UTC),
                        Duration.ZERO))
                .withMessage("retryDelay must be positive");
    }
}