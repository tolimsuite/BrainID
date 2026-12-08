package cn.tolim.brainid.communal.event.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;
import java.util.Map;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.event.EventPostgresTestSupport;
import cn.tolim.brainid.communal.event.domain.OutboxEvent;
import cn.tolim.brainid.communal.event.domain.OutboxStatus;
import cn.tolim.brainid.communal.event.domain.WebhookSubscription;
import cn.tolim.brainid.communal.event.error.EventErrorCodes;
import cn.tolim.brainid.communal.event.persistence.OutboxEventEntity;
import cn.tolim.brainid.communal.event.persistence.OutboxEventMapper;
import cn.tolim.brainid.communal.event.persistence.WebhookDeliveryEntity;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.junit.jupiter.api.Test;

class EventPublisherIntegrationTest extends EventPostgresTestSupport {

    private static final String URL = "https://hooks.example.com/brainid/events";

    @Test
    void appendPersistsPendingEventAndCreatesDeliveryForActiveSubscriber() {
        WebhookSubscription subscription =
                subscriptionService().register(URL, List.of("account.created"));
        Map<String, Object> payload = Map.of("accountId", "42", "action", "created");

        OutboxEvent event = eventPublisher().append("account.created", "account", "42", payload);

        assertThat(event.status()).isEqualTo(OutboxStatus.PENDING);
        assertThat(event.occurredAt()).isEqualTo(NOW);
        assertThat(outboxEvents.find(event.id()).orElseThrow().payload()).isEqualTo(payload);

        List<WebhookDeliveryEntity> created = deliveryEntitiesFor(event.id());
        assertThat(created).singleElement().satisfies(delivery -> {
            assertThat(delivery.getSubscriptionId()).isEqualTo(subscription.id());
            assertThat(delivery.getStatus()).isEqualTo("PENDING");
            assertThat(delivery.getAttempts()).isZero();
        });
    }

    @Test
    void appendPublishesEventImmediatelyWhenNoSubscriberMatches() {
        subscriptionService().register(URL, List.of("account.disabled"));

        OutboxEvent event = eventPublisher().append("account.created", "account", "42", Map.of());

        assertThat(event.status()).isEqualTo(OutboxStatus.PUBLISHED);
        assertThat(deliveryEntitiesFor(event.id())).isEmpty();
        assertThat(outboxEvents.findDue(NOW, 10)).isEmpty();
    }

    @Test
    void appendFansOutOnlyToMatchingActiveSubscriptions() {
        WebhookSubscription both = subscriptionService().register(URL, List.of("account.created", "account.updated"));
        WebhookSubscription single =
                subscriptionService().register("https://hooks.example.com/b", List.of("account.updated"));
        WebhookSubscription disabled =
                subscriptionService().register("https://hooks.example.com/c", List.of("account.created"));
        subscriptionService().disable(disabled.id());

        OutboxEvent updated = eventPublisher().append("account.updated", "account", "42", Map.of());
        OutboxEvent created = eventPublisher().append("account.created", "account", "43", Map.of());

        assertThat(deliveryEntitiesFor(updated.id()))
                .extracting(WebhookDeliveryEntity::getSubscriptionId)
                .containsExactlyInAnyOrder(both.id(), single.id());
        assertThat(deliveryEntitiesFor(created.id()))
                .extracting(WebhookDeliveryEntity::getSubscriptionId)
                .containsExactly(both.id());
    }

    @Test
    void rejectsPayloadAboveTheConfiguredLimit() {
        EventPublisher publisher =
                new EventPublisher(outboxEvents, subscriptions, deliveries, JSON_MAPPER, clock, 32);
        Map<String, Object> payload = Map.of("k", "x".repeat(25));
        assertThat(JSON_MAPPER.writeValueAsBytes(payload)).hasSize(33);

        assertThatExceptionOfType(ValidationException.class)
                .isThrownBy(() -> publisher.append("account.created", "account", "42", payload))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(EventErrorCodes.EVENT_PAYLOAD_TOO_LARGE))
                .withMessage("event payload of 33 bytes exceeds the limit of 32 bytes");
        assertThat(countOutboxEvents()).isZero();
    }

    @Test
    void acceptsPayloadAtTheConfiguredLimit() {
        EventPublisher publisher =
                new EventPublisher(outboxEvents, subscriptions, deliveries, JSON_MAPPER, clock, 32);
        Map<String, Object> payload = Map.of("k", "x".repeat(24));
        assertThat(JSON_MAPPER.writeValueAsBytes(payload)).hasSize(32);

        OutboxEvent event = publisher.append("account.created", "account", "42", payload);

        assertThat(event.id()).isPositive();
        assertThat(countOutboxEvents()).isEqualTo(1);
    }

    @Test
    void rejectsBlankEventTypeAndNullPayload() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> eventPublisher().append(" ", "account", "42", Map.of()))
                .withMessage("eventType must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> eventPublisher().append("account.created", "account", "42", null))
                .withMessage("payload must not be null");
    }

    private long countOutboxEvents() {
        return session.getMapper(OutboxEventMapper.class)
                .selectCount(Wrappers.<OutboxEventEntity>lambdaQuery());
    }
}