package cn.tolim.brainid.communal.event.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Instant;

import org.junit.jupiter.api.Test;

class WebhookDeliveryTest {

    private static final Instant NOW = Instant.parse("2026-05-01T09:00:00Z");

    @Test
    void retryingDeliveryRequiresNextAttempt() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new WebhookDelivery(
                        1, 2, 3, WebhookDeliveryStatus.RETRYING, 1, "connection refused", null, NOW, NOW, 0))
                .withMessage("nextAttemptAt must be present for a retrying delivery");
    }

    @Test
    void finishedDeliveryMustNotCarryASchedule() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new WebhookDelivery(
                        1, 2, 3, WebhookDeliveryStatus.PENDING, 0, null, NOW, NOW, NOW, 0))
                .withMessage("nextAttemptAt must be null for a delivery that is not retrying");
    }

    @Test
    void successfulDeliveryMustNotCarryAnError() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new WebhookDelivery(
                        1, 2, 3, WebhookDeliveryStatus.SUCCESS, 1, "connection refused", null, NOW, NOW, 0))
                .withMessage("lastError must be null for a successful delivery");
    }

    @Test
    void acceptsARetryingDeliveryWithScheduleAndError() {
        WebhookDelivery delivery = new WebhookDelivery(
                1, 2, 3, WebhookDeliveryStatus.RETRYING, 1, "connection refused", NOW.plusSeconds(60), NOW, NOW, 0);

        assertThat(delivery.status()).isEqualTo(WebhookDeliveryStatus.RETRYING);
        assertThat(delivery.nextAttemptAt()).isEqualTo(NOW.plusSeconds(60));
    }
}