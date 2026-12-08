package cn.tolim.brainid.communal.event.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;
import java.util.Map;

import cn.tolim.brainid.communal.event.EventPostgresTestSupport;
import cn.tolim.brainid.communal.event.domain.OutboxEvent;
import cn.tolim.brainid.communal.event.domain.OutboxStatus;
import cn.tolim.brainid.communal.event.domain.WebhookDeliveryStatus;
import cn.tolim.brainid.communal.event.domain.WebhookDispatchReport;
import cn.tolim.brainid.communal.event.domain.WebhookSubscription;
import cn.tolim.brainid.communal.event.persistence.WebhookDeliveryEntity;
import cn.tolim.brainid.communal.event.transport.FakeWebhookTransport;
import cn.tolim.brainid.communal.event.transport.WebhookTransportRequest;
import org.junit.jupiter.api.Test;

class WebhookDispatcherIntegrationTest extends EventPostgresTestSupport {

    private static final String URL = "https://hooks.example.com/brainid/events";

    @Test
    void dispatchesSignedPayloadWithHeadersAndMarksDeliverySucceeded() {
        Map<String, Object> payload = Map.of("accountId", "42", "action", "created");
        WebhookSubscription subscription = subscriptionService().register(URL, List.of("account.created"));
        OutboxEvent event = eventPublisher().append("account.created", "account", "42", payload);
        FakeWebhookTransport transport = new FakeWebhookTransport();
        transport.enqueueResponse(200);

        WebhookDispatchReport report = dispatcher(transport).dispatchDue(NOW, 3);

        assertThat(report).isEqualTo(new WebhookDispatchReport(1, 1, 0, 0));
        WebhookTransportRequest request = transport.requests().getFirst();
        assertThat(request.url()).isEqualTo(URL);
        assertThat(request.headers())
                .containsEntry(WebhookDispatcher.HEADER_EVENT, "account.created")
                .containsEntry(WebhookDispatcher.HEADER_TIMESTAMP, Long.toString(NOW.getEpochSecond()));
        String signature = request.headers().get(WebhookDispatcher.HEADER_SIGNATURE);
        assertThat(signature).matches("[0-9a-f]{64}");
        assertThat(crypto().hmacSignatures().verifyHex(subscription.secretKeyId(), request.body(), signature))
                .isTrue();
        assertThat(JSON_MAPPER.readTree(request.body())).isEqualTo(JSON_MAPPER.valueToTree(payload));

        WebhookDeliveryEntity delivery = deliveryEntitiesFor(event.id()).getFirst();
        assertThat(delivery.getStatus()).isEqualTo(WebhookDeliveryStatus.SUCCESS.name());
        assertThat(delivery.getAttempts()).isEqualTo(1);
        assertThat(delivery.getLastError()).isNull();
        assertThat(delivery.getNextAttemptAt()).isNull();
        assertThat(delivery.getUpdatedAt()).isEqualTo(NOW);
        assertThat(outboxEvents.find(event.id()).orElseThrow().status()).isEqualTo(OutboxStatus.PUBLISHED);
    }

    @Test
    void recordsRetryWithBackoffWhenTransportFails() {
        subscriptionService().register(URL, List.of("account.created"));
        OutboxEvent event = eventPublisher().append("account.created", "account", "42", Map.of("k", "v"));
        FakeWebhookTransport transport = new FakeWebhookTransport();
        transport.enqueueFailure("connection refused");

        WebhookDispatchReport report = dispatcher(transport).dispatchDue(NOW, 3);

        assertThat(report).isEqualTo(new WebhookDispatchReport(1, 0, 1, 0));
        WebhookDeliveryEntity delivery = deliveryEntitiesFor(event.id()).getFirst();
        assertThat(delivery.getStatus()).isEqualTo(WebhookDeliveryStatus.RETRYING.name());
        assertThat(delivery.getAttempts()).isEqualTo(1);
        assertThat(delivery.getLastError()).isEqualTo("connection refused");
        assertThat(delivery.getNextAttemptAt()).isEqualTo(NOW.plus(RETRY_DELAY));
        OutboxEvent reloaded = outboxEvents.find(event.id()).orElseThrow();
        assertThat(reloaded.status()).isEqualTo(OutboxStatus.PENDING);
        assertThat(reloaded.attempts()).isEqualTo(1);
        assertThat(reloaded.nextAttemptAt()).isEqualTo(NOW.plus(RETRY_DELAY));
    }

    @Test
    void recordsFailureForNonSuccessHttpStatus() {
        subscriptionService().register(URL, List.of("account.created"));
        OutboxEvent event = eventPublisher().append("account.created", "account", "42", Map.of());
        FakeWebhookTransport transport = new FakeWebhookTransport();
        transport.enqueueResponse(503);

        WebhookDispatchReport report = dispatcher(transport).dispatchDue(NOW, 3);

        assertThat(report).isEqualTo(new WebhookDispatchReport(1, 0, 1, 0));
        assertThat(deliveryEntitiesFor(event.id()).getFirst().getLastError()).isEqualTo("http status 503");
    }

    @Test
    void retriesOnlyAfterTheBackoffAndThenSucceeds() {
        subscriptionService().register(URL, List.of("account.created"));
        OutboxEvent event = eventPublisher().append("account.created", "account", "42", Map.of());
        FakeWebhookTransport transport = new FakeWebhookTransport();
        transport.enqueueFailure("connection refused");
        transport.enqueueResponse(200);
        WebhookDispatcher dispatcher = dispatcher(transport);

        assertThat(dispatcher.dispatchDue(NOW, 3)).isEqualTo(new WebhookDispatchReport(1, 0, 1, 0));
        assertThat(dispatcher.dispatchDue(NOW.plusSeconds(30), 3))
                .isEqualTo(new WebhookDispatchReport(0, 0, 0, 0));
        assertThat(transport.requests()).hasSize(1);
        assertThat(dispatcher.dispatchDue(NOW.plus(RETRY_DELAY), 3))
                .isEqualTo(new WebhookDispatchReport(1, 1, 0, 0));

        assertThat(transport.requests()).hasSize(2);
        WebhookDeliveryEntity delivery = deliveryEntitiesFor(event.id()).getFirst();
        assertThat(delivery.getStatus()).isEqualTo(WebhookDeliveryStatus.SUCCESS.name());
        assertThat(delivery.getAttempts()).isEqualTo(2);
        assertThat(outboxEvents.find(event.id()).orElseThrow().status()).isEqualTo(OutboxStatus.PUBLISHED);
    }

    @Test
    void marksDeliveryAndEventFailedAtTheAttemptCeiling() {
        subscriptionService().register(URL, List.of("account.created"));
        OutboxEvent event = eventPublisher().append("account.created", "account", "42", Map.of());
        FakeWebhookTransport transport = new FakeWebhookTransport();
        transport.enqueueFailure("connection refused");
        transport.enqueueFailure("connection refused");
        WebhookDispatcher dispatcher = dispatcher(transport);

        assertThat(dispatcher.dispatchDue(NOW, 2)).isEqualTo(new WebhookDispatchReport(1, 0, 1, 0));
        assertThat(dispatcher.dispatchDue(NOW.plus(RETRY_DELAY), 2))
                .isEqualTo(new WebhookDispatchReport(1, 0, 0, 1));

        WebhookDeliveryEntity delivery = deliveryEntitiesFor(event.id()).getFirst();
        assertThat(delivery.getStatus()).isEqualTo(WebhookDeliveryStatus.FAILED.name());
        assertThat(delivery.getAttempts()).isEqualTo(2);
        assertThat(delivery.getLastError()).isEqualTo("connection refused");
        assertThat(delivery.getNextAttemptAt()).isNull();
        OutboxEvent reloaded = outboxEvents.find(event.id()).orElseThrow();
        assertThat(reloaded.status()).isEqualTo(OutboxStatus.FAILED);
        assertThat(reloaded.attempts()).isEqualTo(2);
        assertThat(dispatcher.dispatchDue(NOW.plusSeconds(600), 2))
                .isEqualTo(new WebhookDispatchReport(0, 0, 0, 0));
    }

    @Test
    void marksDeliveryFailedWithoutSendingWhenTheCeilingIsAlreadyReached() {
        subscriptionService().register(URL, List.of("account.created"));
        OutboxEvent event = eventPublisher().append("account.created", "account", "42", Map.of());
        deliveries.markRetry(
                deliveryEntitiesFor(event.id()).getFirst().getId(), 2, "connection refused", NOW, NOW);
        FakeWebhookTransport transport = new FakeWebhookTransport();

        WebhookDispatchReport report = dispatcher(transport).dispatchDue(NOW, 2);

        assertThat(report).isEqualTo(new WebhookDispatchReport(1, 0, 0, 1));
        assertThat(transport.requests()).isEmpty();
        WebhookDeliveryEntity delivery = deliveryEntitiesFor(event.id()).getFirst();
        assertThat(delivery.getStatus()).isEqualTo(WebhookDeliveryStatus.FAILED.name());
        assertThat(delivery.getAttempts()).isEqualTo(2);
        assertThat(delivery.getLastError()).isEqualTo("connection refused");
        assertThat(outboxEvents.find(event.id()).orElseThrow().status()).isEqualTo(OutboxStatus.FAILED);
    }

    @Test
    void marksDeliveryFailedWhenTheSubscriptionWasDisabledBeforeDispatch() {
        WebhookSubscription subscription = subscriptionService().register(URL, List.of("account.created"));
        OutboxEvent event = eventPublisher().append("account.created", "account", "42", Map.of());
        subscriptionService().disable(subscription.id());
        FakeWebhookTransport transport = new FakeWebhookTransport();
        transport.enqueueResponse(200);

        WebhookDispatchReport report = dispatcher(transport).dispatchDue(NOW, 3);

        assertThat(report).isEqualTo(new WebhookDispatchReport(1, 0, 0, 1));
        assertThat(transport.requests()).isEmpty();
        WebhookDeliveryEntity delivery = deliveryEntitiesFor(event.id()).getFirst();
        assertThat(delivery.getStatus()).isEqualTo(WebhookDeliveryStatus.FAILED.name());
        assertThat(delivery.getLastError()).isEqualTo("subscription is disabled");
        assertThat(outboxEvents.find(event.id()).orElseThrow().status()).isEqualTo(OutboxStatus.FAILED);
    }

    @Test
    void skipsDeliveriesThatAreNotDueYet() {
        subscriptionService().register(URL, List.of("account.created"));
        OutboxEvent event = eventPublisher().append("account.created", "account", "42", Map.of());
        deliveries.markRetry(
                deliveryEntitiesFor(event.id()).getFirst().getId(),
                1,
                "connection refused",
                NOW.plus(RETRY_DELAY),
                NOW);
        FakeWebhookTransport transport = new FakeWebhookTransport();

        assertThat(dispatcher(transport).dispatchDue(NOW, 3)).isEqualTo(new WebhookDispatchReport(0, 0, 0, 0));
        assertThat(transport.requests()).isEmpty();
    }

    @Test
    void rejectsNullNowAndNonPositiveMaxAttempts() {
        FakeWebhookTransport transport = new FakeWebhookTransport();
        WebhookDispatcher dispatcher = dispatcher(transport);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> dispatcher.dispatchDue(null, 3))
                .withMessage("now must not be null");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> dispatcher.dispatchDue(NOW, 0))
                .withMessage("maxAttempts must be positive");
    }
}