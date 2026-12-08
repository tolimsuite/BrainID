package cn.tolim.brainid.communal.event.service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import cn.tolim.brainid.communal.crypto.signature.HmacSignatures;
import cn.tolim.brainid.communal.event.domain.OutboxEvent;
import cn.tolim.brainid.communal.event.domain.WebhookDelivery;
import cn.tolim.brainid.communal.event.domain.WebhookDeliveryStatus;
import cn.tolim.brainid.communal.event.domain.WebhookDispatchReport;
import cn.tolim.brainid.communal.event.domain.WebhookSubscription;
import cn.tolim.brainid.communal.event.domain.WebhookSubscriptionStatus;
import cn.tolim.brainid.communal.event.repository.OutboxEventRepository;
import cn.tolim.brainid.communal.event.repository.WebhookDeliveryRepository;
import cn.tolim.brainid.communal.event.repository.WebhookSubscriptionRepository;
import cn.tolim.brainid.communal.event.transport.WebhookTransport;
import cn.tolim.brainid.communal.event.transport.WebhookTransportException;
import cn.tolim.brainid.communal.event.transport.WebhookTransportRequest;
import cn.tolim.brainid.communal.event.transport.WebhookTransportResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

public final class WebhookDispatcher {

    public static final String HEADER_EVENT = "X-BrainID-Event";
    public static final String HEADER_TIMESTAMP = "X-BrainID-Timestamp";
    public static final String HEADER_SIGNATURE = "X-BrainID-Signature";

    private static final Logger LOGGER = LoggerFactory.getLogger(WebhookDispatcher.class);

    private final WebhookDeliveryRepository deliveries;
    private final OutboxEventRepository events;
    private final WebhookSubscriptionRepository subscriptions;
    private final WebhookTransport transport;
    private final HmacSignatures hmacSignatures;
    private final JsonMapper jsonMapper;
    private final Duration retryDelay;

    public WebhookDispatcher(
            WebhookDeliveryRepository deliveries,
            OutboxEventRepository events,
            WebhookSubscriptionRepository subscriptions,
            WebhookTransport transport,
            HmacSignatures hmacSignatures,
            JsonMapper jsonMapper,
            Duration retryDelay) {
        if (retryDelay == null || retryDelay.isNegative() || retryDelay.isZero()) {
            throw new IllegalArgumentException("retryDelay must be positive");
        }
        this.deliveries = deliveries;
        this.events = events;
        this.subscriptions = subscriptions;
        this.transport = transport;
        this.hmacSignatures = hmacSignatures;
        this.jsonMapper = jsonMapper;
        this.retryDelay = retryDelay;
    }

    public WebhookDispatchReport dispatchDue(Instant now, int maxAttempts) {
        if (now == null) {
            throw new IllegalArgumentException("now must not be null");
        }
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("maxAttempts must be positive");
        }
        List<WebhookDelivery> due = deliveries.findDue(now);
        int succeeded = 0;
        int retrying = 0;
        int failed = 0;
        for (WebhookDelivery delivery : due) {
            WebhookDeliveryStatus outcome = deliver(delivery, now, maxAttempts);
            switch (outcome) {
                case SUCCESS -> succeeded++;
                case RETRYING -> retrying++;
                case FAILED -> failed++;
                case PENDING ->
                        throw new IllegalStateException("dispatch produced a pending delivery: " + delivery.id());
            }
        }
        WebhookDispatchReport report = new WebhookDispatchReport(due.size(), succeeded, retrying, failed);
        LOGGER.debug("webhook dispatch pass completed: due={}, succeeded={}, retrying={}, failed={}",
                report.due(), report.succeeded(), report.retrying(), report.failed());
        return report;
    }

    private WebhookDeliveryStatus deliver(WebhookDelivery delivery, Instant now, int maxAttempts) {
        OutboxEvent event = events.find(delivery.eventId())
                .orElseThrow(() -> new IllegalStateException(
                        "outbox event not found for delivery: " + delivery.id()));
        if (delivery.attempts() >= maxAttempts) {
            return fail(delivery, event, delivery.attempts(), delivery.lastError(), now, maxAttempts);
        }
        WebhookSubscription subscription = subscriptions.find(delivery.subscriptionId())
                .orElseThrow(() -> new IllegalStateException(
                        "webhook subscription not found for delivery: " + delivery.id()));
        if (subscription.status() != WebhookSubscriptionStatus.ACTIVE) {
            deliveries.markFailed(delivery.id(), delivery.attempts(), "subscription is disabled", now);
            events.markFailed(event.id(), delivery.attempts(), now);
            return WebhookDeliveryStatus.FAILED;
        }
        int attempts = delivery.attempts() + 1;
        byte[] body = encode(event.payload());
        String signature = hmacSignatures.signHex(subscription.secretKeyId(), body);
        WebhookTransportRequest request = new WebhookTransportRequest(
                subscription.url(),
                Map.of(
                        HEADER_EVENT, event.eventType(),
                        HEADER_TIMESTAMP, Long.toString(now.getEpochSecond()),
                        HEADER_SIGNATURE, signature),
                body);
        String failure;
        try {
            WebhookTransportResponse response = transport.post(request);
            failure = response.successful() ? null : "http status " + response.statusCode();
        } catch (WebhookTransportException e) {
            failure = failureMessage(e);
        }
        if (failure == null) {
            deliveries.markSucceeded(delivery.id(), attempts, now);
            events.markPublished(event.id(), now);
            return WebhookDeliveryStatus.SUCCESS;
        }
        return fail(delivery, event, attempts, failure, now, maxAttempts);
    }

    private WebhookDeliveryStatus fail(
            WebhookDelivery delivery,
            OutboxEvent event,
            int attempts,
            String lastError,
            Instant now,
            int maxAttempts) {
        if (attempts >= maxAttempts) {
            deliveries.markFailed(delivery.id(), attempts, lastError, now);
            events.markFailed(event.id(), attempts, now);
            return WebhookDeliveryStatus.FAILED;
        }
        Instant nextAttemptAt = now.plus(retryDelay);
        deliveries.markRetry(delivery.id(), attempts, lastError, nextAttemptAt, now);
        events.markRetry(event.id(), attempts, nextAttemptAt, now);
        return WebhookDeliveryStatus.RETRYING;
    }

    private byte[] encode(Map<String, Object> payload) {
        try {
            return jsonMapper.writeValueAsBytes(payload);
        } catch (JacksonException e) {
            throw new IllegalStateException("failed to encode event payload as JSON", e);
        }
    }

    private static String failureMessage(WebhookTransportException exception) {
        String message = exception.getMessage();
        return message == null || message.isBlank() ? exception.getClass().getSimpleName() : message;
    }
}