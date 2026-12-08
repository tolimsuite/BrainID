package cn.tolim.brainid.notify.core.stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import cn.tolim.brainid.notify.core.NotificationChannel;
import cn.tolim.brainid.notify.core.model.NotificationStatus;
import cn.tolim.brainid.notify.core.model.StoredNotification;
import org.junit.jupiter.api.Test;

class InMemoryNotificationStreamRegistryTest {

    private static final Instant CREATED_AT = Instant.parse("2026-01-01T00:00:00Z");

    private final InMemoryNotificationStreamRegistry registry = new InMemoryNotificationStreamRegistry();

    @Test
    void deliversPublishedNotificationToSubscribedRecipient() {
        List<StoredNotification> received = new ArrayList<>();
        registry.subscribe("stream@example.com", received::add);
        StoredNotification notification = notification(1L, "stream@example.com");

        registry.publish(notification);

        assertThat(received).containsExactly(notification);
    }

    @Test
    void stopsDeliveryAfterSubscriptionClosed() {
        List<StoredNotification> received = new ArrayList<>();
        NotificationSubscription subscription = registry.subscribe("stream@example.com", received::add);

        subscription.close();
        subscription.close();
        registry.publish(notification(1L, "stream@example.com"));

        assertThat(received).isEmpty();
    }

    @Test
    void deliversOnlyToMatchingRecipient() {
        List<StoredNotification> matching = new ArrayList<>();
        List<StoredNotification> other = new ArrayList<>();
        registry.subscribe("stream@example.com", matching::add);
        registry.subscribe("other@example.com", other::add);

        registry.publish(notification(1L, "stream@example.com"));

        assertThat(matching).hasSize(1);
        assertThat(other).isEmpty();
    }

    @Test
    void keepsDeliveringWhenOneListenerFails() {
        List<StoredNotification> received = new ArrayList<>();
        registry.subscribe("stream@example.com", notification -> {
            throw new IllegalStateException("connection closed");
        });
        registry.subscribe("stream@example.com", received::add);

        registry.publish(notification(1L, "stream@example.com"));

        assertThat(received).hasSize(1);
    }

    @Test
    void rejectsBlankRecipient() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> registry.subscribe(" ", notification -> {
                }))
                .withMessage("recipient must not be blank");
    }

    @Test
    void rejectsNullListener() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> registry.subscribe("stream@example.com", null))
                .withMessage("listener must not be null");
    }

    @Test
    void rejectsNullNotification() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> registry.publish(null))
                .withMessage("notification must not be null");
    }

    private static StoredNotification notification(long id, String recipient) {
        return new StoredNotification(
                id, NotificationChannel.EMAIL, recipient, "Welcome", "Hello there",
                NotificationStatus.SENT, CREATED_AT, CREATED_AT);
    }
}