package cn.tolim.brainid.communal.event.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.event.domain.DomainEvent;
import cn.tolim.brainid.communal.event.domain.OutboxEvent;
import cn.tolim.brainid.communal.event.domain.WebhookSubscription;
import cn.tolim.brainid.communal.event.error.EventErrorCodes;
import cn.tolim.brainid.communal.event.repository.OutboxEventRepository;
import cn.tolim.brainid.communal.event.repository.WebhookDeliveryRepository;
import cn.tolim.brainid.communal.event.repository.WebhookSubscriptionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

public final class EventPublisher {

    private static final Logger LOGGER = LoggerFactory.getLogger(EventPublisher.class);

    private final OutboxEventRepository events;
    private final WebhookSubscriptionRepository subscriptions;
    private final WebhookDeliveryRepository deliveries;
    private final JsonMapper jsonMapper;
    private final Clock clock;
    private final int payloadMaxBytes;

    public EventPublisher(
            OutboxEventRepository events,
            WebhookSubscriptionRepository subscriptions,
            WebhookDeliveryRepository deliveries,
            JsonMapper jsonMapper,
            Clock clock,
            int payloadMaxBytes) {
        if (payloadMaxBytes < 1) {
            throw new IllegalArgumentException("payloadMaxBytes must be positive");
        }
        this.events = events;
        this.subscriptions = subscriptions;
        this.deliveries = deliveries;
        this.jsonMapper = jsonMapper;
        this.clock = clock;
        this.payloadMaxBytes = payloadMaxBytes;
    }

    public OutboxEvent append(String eventType, String aggregateType, String aggregateId, Map<String, Object> payload) {
        DomainEvent event = new DomainEvent(eventType, aggregateType, aggregateId, payload);
        byte[] encoded = encode(event.payload());
        if (encoded.length > payloadMaxBytes) {
            throw new ValidationException(
                    EventErrorCodes.EVENT_PAYLOAD_TOO_LARGE,
                    "event payload of " + encoded.length + " bytes exceeds the limit of " + payloadMaxBytes + " bytes");
        }
        Instant now = clock.instant();
        OutboxEvent appended = events.append(event, now);
        List<WebhookSubscription> subscribers = subscriptions.listActiveFor(event.eventType());
        for (WebhookSubscription subscriber : subscribers) {
            deliveries.append(subscriber.id(), appended.id(), now);
        }
        LOGGER.debug("outbox event appended: id={}, eventType={}, subscribers={}",
                appended.id(), event.eventType(), subscribers.size());
        if (subscribers.isEmpty()) {
            // nothing to deliver, so the event is published in the same call instead of waiting for a relay
            events.markPublished(appended.id(), now);
            return events.find(appended.id())
                    .orElseThrow(() ->
                            new IllegalStateException("outbox event missing after publish: " + appended.id()));
        }
        return appended;
    }

    private byte[] encode(Map<String, Object> payload) {
        try {
            return jsonMapper.writeValueAsBytes(payload);
        } catch (JacksonException e) {
            throw new IllegalStateException("failed to encode event payload as JSON", e);
        }
    }
}