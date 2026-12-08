package cn.tolim.brainid.notify.core.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.temporal.ChronoUnit;
import java.util.List;

import cn.tolim.brainid.notify.core.Notification;
import cn.tolim.brainid.notify.core.NotificationChannel;
import cn.tolim.brainid.notify.core.model.NotificationStatus;
import cn.tolim.brainid.notify.core.model.StoredNotification;
import cn.tolim.brainid.notify.core.support.PostgresNotifyTestSupport;
import org.junit.jupiter.api.Test;

class MybatisNotificationRepositoryIntegrationTest extends PostgresNotifyTestSupport {

    private static final Notification NOTIFICATION =
            new Notification(NotificationChannel.EMAIL, "inbox@example.com", "Welcome", "Hello there");

    @Test
    void persistsNotificationAsPending() {
        StoredNotification stored = notificationRepository.save(NOTIFICATION);

        assertThat(stored.id()).isPositive();
        assertThat(stored.channel()).isEqualTo(NotificationChannel.EMAIL);
        assertThat(stored.recipient()).isEqualTo("inbox@example.com");
        assertThat(stored.subject()).isEqualTo("Welcome");
        assertThat(stored.body()).isEqualTo("Hello there");
        assertThat(stored.status()).isEqualTo(NotificationStatus.PENDING);
        assertThat(stored.createdAt()).isNotNull();
        assertThat(stored.sentAt()).isNull();

        StoredNotification reloaded = notificationRepository.findById(stored.id()).orElseThrow();
        assertThat(reloaded.status()).isEqualTo(NotificationStatus.PENDING);
        assertThat(reloaded.createdAt()).isEqualTo(stored.createdAt().truncatedTo(ChronoUnit.MICROS));
        assertThat(reloaded.sentAt()).isNull();
    }

    @Test
    void marksNotificationSentWithSentAt() {
        StoredNotification stored = notificationRepository.save(NOTIFICATION);

        StoredNotification sent = notificationRepository.markSent(stored.id(), stored.createdAt().plusSeconds(5));

        assertThat(sent.status()).isEqualTo(NotificationStatus.SENT);
        assertThat(sent.sentAt()).isEqualTo(stored.createdAt().plusSeconds(5).truncatedTo(ChronoUnit.MICROS));
        StoredNotification reloaded = notificationRepository.findById(stored.id()).orElseThrow();
        assertThat(reloaded.status()).isEqualTo(NotificationStatus.SENT);
        assertThat(reloaded.sentAt()).isNotNull();
    }

    @Test
    void marksNotificationFailed() {
        StoredNotification stored = notificationRepository.save(NOTIFICATION);

        notificationRepository.markFailed(stored.id());

        StoredNotification reloaded = notificationRepository.findById(stored.id()).orElseThrow();
        assertThat(reloaded.status()).isEqualTo(NotificationStatus.FAILED);
        assertThat(reloaded.sentAt()).isNull();
    }

    @Test
    void returnsInboxNewestFirst() {
        StoredNotification first = notificationRepository.save(
                new Notification(NotificationChannel.EMAIL, "inbox@example.com", "First", "First body"));
        StoredNotification second = notificationRepository.save(
                new Notification(NotificationChannel.EMAIL, "inbox@example.com", "Second", "Second body"));
        StoredNotification third = notificationRepository.save(
                new Notification(NotificationChannel.SMS, "inbox@example.com", null, "Third body"));

        List<StoredNotification> inbox = notificationRepository.findInbox("inbox@example.com", 10);

        assertThat(inbox).extracting(StoredNotification::id)
                .containsExactly(third.id(), second.id(), first.id());
    }

    @Test
    void filtersInboxByRecipientAndLimit() {
        notificationRepository.save(
                new Notification(NotificationChannel.EMAIL, "inbox@example.com", "First", "First body"));
        StoredNotification second = notificationRepository.save(
                new Notification(NotificationChannel.EMAIL, "inbox@example.com", "Second", "Second body"));
        StoredNotification third = notificationRepository.save(
                new Notification(NotificationChannel.EMAIL, "inbox@example.com", "Third", "Third body"));
        notificationRepository.save(
                new Notification(NotificationChannel.EMAIL, "other@example.com", "Other", "Other body"));

        List<StoredNotification> inbox = notificationRepository.findInbox("inbox@example.com", 2);

        assertThat(inbox).extracting(StoredNotification::id).containsExactly(third.id(), second.id());
    }
}