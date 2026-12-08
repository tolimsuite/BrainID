package cn.tolim.brainid.notify.core.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Instant;

import cn.tolim.brainid.notify.core.NotificationChannel;
import org.junit.jupiter.api.Test;

class NotificationDeliveryDraftTest {

    private static final Instant CREATED_AT = Instant.parse("2026-01-01T00:00:00Z");

    @Test
    void keepsRetryingDraftState() {
        NotificationDeliveryDraft draft = new NotificationDeliveryDraft(
                22L, NotificationChannel.EMAIL, "user@example.com", DeliveryStatus.RETRYING,
                1, "smtp unavailable", CREATED_AT.plusSeconds(300), CREATED_AT);

        assertThat(draft.notificationId()).isEqualTo(22L);
        assertThat(draft.status()).isEqualTo(DeliveryStatus.RETRYING);
        assertThat(draft.attempts()).isEqualTo(1);
        assertThat(draft.lastError()).isEqualTo("smtp unavailable");
        assertThat(draft.nextAttemptAt()).isEqualTo(CREATED_AT.plusSeconds(300));
        assertThat(draft.createdAt()).isEqualTo(CREATED_AT);
    }

    @Test
    void rejectsNonPositiveNotificationId() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new NotificationDeliveryDraft(
                        0L, NotificationChannel.EMAIL, "user@example.com", DeliveryStatus.SUCCESS,
                        1, null, null, CREATED_AT))
                .withMessage("notificationId must be positive");
    }

    @Test
    void rejectsDraftWithoutCreatedAt() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new NotificationDeliveryDraft(
                        22L, NotificationChannel.EMAIL, "user@example.com", DeliveryStatus.SUCCESS,
                        1, null, null, null))
                .withMessage("createdAt must not be null");
    }

    @Test
    void rejectsBlankRecipient() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new NotificationDeliveryDraft(
                        22L, NotificationChannel.EMAIL, " ", DeliveryStatus.SUCCESS,
                        1, null, null, CREATED_AT))
                .withMessage("recipient must not be blank");
    }
}