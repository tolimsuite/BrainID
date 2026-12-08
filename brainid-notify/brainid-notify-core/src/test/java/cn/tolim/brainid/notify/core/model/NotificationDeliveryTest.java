package cn.tolim.brainid.notify.core.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Instant;

import cn.tolim.brainid.notify.core.NotificationChannel;
import org.junit.jupiter.api.Test;

class NotificationDeliveryTest {

    private static final Instant CREATED_AT = Instant.parse("2026-01-01T00:00:00Z");
    private static final Instant UPDATED_AT = Instant.parse("2026-01-01T00:05:00Z");

    @Test
    void keepsSuccessfulDeliveryState() {
        NotificationDelivery delivery = delivery(DeliveryStatus.SUCCESS, 1, null, null);

        assertThat(delivery.id()).isEqualTo(11L);
        assertThat(delivery.notificationId()).isEqualTo(22L);
        assertThat(delivery.channel()).isEqualTo(NotificationChannel.EMAIL);
        assertThat(delivery.recipient()).isEqualTo("user@example.com");
        assertThat(delivery.status()).isEqualTo(DeliveryStatus.SUCCESS);
        assertThat(delivery.attempts()).isEqualTo(1);
        assertThat(delivery.lastError()).isNull();
        assertThat(delivery.nextAttemptAt()).isNull();
        assertThat(delivery.createdAt()).isEqualTo(CREATED_AT);
        assertThat(delivery.updatedAt()).isEqualTo(UPDATED_AT);
    }

    @Test
    void replacesStateAndKeepsIdentityOnAttemptResult() {
        NotificationDelivery retrying =
                delivery(DeliveryStatus.RETRYING, 1, "smtp unavailable", CREATED_AT.plusSeconds(60));

        NotificationDelivery failed =
                retrying.withAttemptResult(DeliveryStatus.FAILED, 3, "smtp unavailable", null, UPDATED_AT);

        assertThat(failed.id()).isEqualTo(retrying.id());
        assertThat(failed.notificationId()).isEqualTo(retrying.notificationId());
        assertThat(failed.createdAt()).isEqualTo(retrying.createdAt());
        assertThat(failed.status()).isEqualTo(DeliveryStatus.FAILED);
        assertThat(failed.attempts()).isEqualTo(3);
        assertThat(failed.lastError()).isEqualTo("smtp unavailable");
        assertThat(failed.nextAttemptAt()).isNull();
        assertThat(failed.updatedAt()).isEqualTo(UPDATED_AT);
    }

    @Test
    void rejectsNonPositiveIdentifiers() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new NotificationDelivery(
                        0L, 22L, NotificationChannel.EMAIL, "user@example.com",
                        DeliveryStatus.SUCCESS, 1, null, null, CREATED_AT, UPDATED_AT))
                .withMessage("id must be positive");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new NotificationDelivery(
                        11L, 0L, NotificationChannel.EMAIL, "user@example.com",
                        DeliveryStatus.SUCCESS, 1, null, null, CREATED_AT, UPDATED_AT))
                .withMessage("notificationId must be positive");
    }

    @Test
    void rejectsNonPositiveAttempts() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> delivery(DeliveryStatus.SUCCESS, 0, null, null))
                .withMessage("attempts must be positive");
    }

    @Test
    void rejectsRetryingDeliveryWithoutNextAttemptAt() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> delivery(DeliveryStatus.RETRYING, 1, "smtp unavailable", null))
                .withMessage("nextAttemptAt must be present for a retrying delivery");
    }

    @Test
    void rejectsFinishedDeliveryWithNextAttemptAt() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> delivery(DeliveryStatus.FAILED, 1, "smtp unavailable", CREATED_AT))
                .withMessage("nextAttemptAt must be null for a finished delivery");
    }

    @Test
    void rejectsSuccessfulDeliveryWithLastError() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> delivery(DeliveryStatus.SUCCESS, 1, "smtp unavailable", null))
                .withMessage("lastError must be null for a successful delivery");
    }

    private static NotificationDelivery delivery(
            DeliveryStatus status, int attempts, String lastError, Instant nextAttemptAt) {
        return new NotificationDelivery(
                11L, 22L, NotificationChannel.EMAIL, "user@example.com",
                status, attempts, lastError, nextAttemptAt, CREATED_AT, UPDATED_AT);
    }
}