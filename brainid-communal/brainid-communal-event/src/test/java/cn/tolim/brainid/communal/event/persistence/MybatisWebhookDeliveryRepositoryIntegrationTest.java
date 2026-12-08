package cn.tolim.brainid.communal.event.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import cn.tolim.brainid.communal.event.EventPostgresTestSupport;
import cn.tolim.brainid.communal.event.domain.OutboxEvent;
import cn.tolim.brainid.communal.event.domain.WebhookDelivery;
import cn.tolim.brainid.communal.event.domain.WebhookDeliveryStatus;
import cn.tolim.brainid.communal.event.domain.WebhookSubscription;
import org.junit.jupiter.api.Test;

class MybatisWebhookDeliveryRepositoryIntegrationTest extends EventPostgresTestSupport {

    @Test
    void appendsPendingDeliveryForSubscriptionAndEvent() {
        WebhookSubscription subscription = registerSubscription("https://hooks.example.com/brainid", "account.created");
        OutboxEvent event = appendPendingEvent("account.created");

        WebhookDelivery appended = deliveries.append(subscription.id(), event.id(), NOW);

        assertThat(appended.id()).isPositive();
        assertThat(appended.subscriptionId()).isEqualTo(subscription.id());
        assertThat(appended.eventId()).isEqualTo(event.id());
        assertThat(appended.status()).isEqualTo(WebhookDeliveryStatus.PENDING);
        assertThat(appended.attempts()).isZero();
        assertThat(appended.lastError()).isNull();
        assertThat(appended.nextAttemptAt()).isNull();
        assertThat(appended.createdAt()).isEqualTo(NOW);
        assertThat(appended.updatedAt()).isEqualTo(NOW);
        assertThat(appended.version()).isZero();
        assertThat(deliveries.find(appended.id())).contains(appended);
    }

    @Test
    void findsPendingAndDueRetryingDeliveries() {
        WebhookSubscription subscription = registerSubscription("https://hooks.example.com/brainid", "account.created");
        OutboxEvent first = appendPendingEvent("account.created");
        OutboxEvent second = appendPendingEvent("account.created");
        WebhookDelivery pending = deliveries.append(subscription.id(), first.id(), NOW);
        WebhookDelivery retrying = deliveries.append(subscription.id(), second.id(), NOW);
        deliveries.markRetry(retrying.id(), 1, "http status 500", NOW.plus(Duration.ofSeconds(30)), NOW);

        assertThat(deliveries.findDue(NOW)).extracting(WebhookDelivery::id).containsExactly(pending.id());
        assertThat(deliveries.findDue(NOW.plus(Duration.ofSeconds(30))))
                .extracting(WebhookDelivery::id)
                .containsExactly(pending.id(), retrying.id());
    }

    @Test
    void markSucceededClearsErrorAndSchedule() {
        WebhookSubscription subscription = registerSubscription("https://hooks.example.com/brainid", "account.created");
        OutboxEvent event = appendPendingEvent("account.created");
        WebhookDelivery delivery = deliveries.append(subscription.id(), event.id(), NOW);
        deliveries.markRetry(delivery.id(), 1, "connection refused", NOW.plus(Duration.ofSeconds(30)), NOW);

        deliveries.markSucceeded(delivery.id(), 2, NOW.plus(Duration.ofSeconds(60)));

        WebhookDeliveryEntity entity = deliveryEntity(delivery.id());
        assertThat(entity.getStatus()).isEqualTo(WebhookDeliveryStatus.SUCCESS.name());
        assertThat(entity.getAttempts()).isEqualTo(2);
        assertThat(entity.getLastError()).isNull();
        assertThat(entity.getNextAttemptAt()).isNull();
        assertThat(entity.getUpdatedAt()).isEqualTo(NOW.plus(Duration.ofSeconds(60)));
        assertThat(entity.getVersion()).isEqualTo(2);
    }

    @Test
    void markRetryAndMarkFailedRecordTheLastError() {
        WebhookSubscription subscription = registerSubscription("https://hooks.example.com/brainid", "account.created");
        OutboxEvent event = appendPendingEvent("account.created");
        WebhookDelivery delivery = deliveries.append(subscription.id(), event.id(), NOW);

        deliveries.markRetry(
                delivery.id(), 1, "connection refused", NOW.plus(Duration.ofSeconds(30)), NOW.plusSeconds(1));

        WebhookDelivery retried = deliveries.find(delivery.id()).orElseThrow();
        assertThat(retried.status()).isEqualTo(WebhookDeliveryStatus.RETRYING);
        assertThat(retried.attempts()).isEqualTo(1);
        assertThat(retried.lastError()).isEqualTo("connection refused");
        assertThat(retried.nextAttemptAt()).isEqualTo(NOW.plus(Duration.ofSeconds(30)));
        assertThat(retried.updatedAt()).isEqualTo(NOW.plusSeconds(1));

        deliveries.markFailed(delivery.id(), 2, "connection refused", NOW.plusSeconds(2));

        WebhookDelivery failed = deliveries.find(delivery.id()).orElseThrow();
        assertThat(failed.status()).isEqualTo(WebhookDeliveryStatus.FAILED);
        assertThat(failed.attempts()).isEqualTo(2);
        assertThat(failed.lastError()).isEqualTo("connection refused");
        assertThat(failed.nextAttemptAt()).isNull();
        assertThat(deliveries.findDue(NOW.plus(Duration.ofDays(1)))).isEmpty();
    }

    @Test
    void returnsEmptyForUnknownDeliveryId() {
        assertThat(deliveries.find(999_999L)).isEmpty();
    }
}