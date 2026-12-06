package cn.tolim.brainid.mgpt.event;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.event.ChainVerification;
import cn.tolim.brainid.communal.data.event.Deliveries;
import cn.tolim.brainid.communal.data.event.EventPage;
import cn.tolim.brainid.communal.data.event.EventRecord;
import cn.tolim.brainid.communal.data.event.EventStore;
import cn.tolim.brainid.communal.data.event.WebhookDelivery;
import cn.tolim.brainid.communal.data.event.WebhookSubscription;
import cn.tolim.brainid.communal.data.event.WebhookSubscriptionRepository;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

@Service
public class EventApplicationService {

    private final EventStore eventStore;
    private final Deliveries deliveries;
    private final WebhookSubscriptionRepository subscriptionRepository;

    public EventApplicationService(EventStore eventStore,
                                   Deliveries deliveries,
                                   WebhookSubscriptionRepository subscriptionRepository) {
        this.eventStore = eventStore;
        this.deliveries = deliveries;
        this.subscriptionRepository = subscriptionRepository;
    }

    public EventViews.Page<EventViews.EventView> fetch(String eventType, String aggregate,
                                                       String from, String to,
                                                       Integer page, Integer size,
                                                       UserInfo currentUser) {
        EventPage<EventRecord> events = eventStore.page(currentUser.getInstId(), eventType,
                aggregate, parseInstant(from, "from"), parseInstant(to, "to"), page, size);
        return new EventViews.Page<>(events.page(), events.size(), events.total(),
                events.rows().stream().map(EventApplicationService::view).toList());
    }

    public EventViews.EventView get(String id, UserInfo currentUser) {
        return view(eventStore.get(currentUser.getInstId(), id));
    }

    public EventViews.Page<EventViews.DeliveryView> deliveries(String eventId, Integer page,
                                                               Integer size, UserInfo currentUser) {
        String instId = currentUser.getInstId();
        eventStore.get(instId, eventId);
        EventPage<WebhookDelivery> pageOfDeliveries =
                deliveries.pageByEvent(instId, eventId, page, size);
        return new EventViews.Page<>(pageOfDeliveries.page(), pageOfDeliveries.size(),
                pageOfDeliveries.total(), pageOfDeliveries.rows().stream()
                        .map(EventApplicationService::deliveryView)
                        .toList());
    }

    public EventViews.VerifyResult verify(UserInfo currentUser) {
        ChainVerification verification = eventStore.verifyChain(currentUser.getInstId());
        return new EventViews.VerifyResult(verification.valid(), verification.checked(),
                verification.firstBrokenId(), verification.firstBrokenSeq(),
                verification.expectedHash(), verification.actualHash(),
                verification.expectedPreviousHash(), verification.actualPreviousHash());
    }

    public EventViews.ReplayResult replay(EventViews.ReplayRequest request, UserInfo currentUser) {
        String instId = currentUser.getInstId();
        List<EventRecord> selected = select(request, instId);
        List<WebhookSubscription> subscriptions = subscriptionRepository.active(instId);
        int enqueued = 0;
        for (EventRecord event : selected) {
            enqueued += deliveries.enqueue(event, subscriptions).size();
        }
        return new EventViews.ReplayResult(enqueued);
    }

    private List<EventRecord> select(EventViews.ReplayRequest request, String instId) {
        if (request.eventIds() != null && !request.eventIds().isEmpty()) {
            List<EventRecord> selected = new ArrayList<>();
            for (String id : request.eventIds()) {
                selected.add(eventStore.get(instId, id));
            }
            return selected;
        }
        if (request.from() != null && request.to() != null) {
            if (request.from().isAfter(request.to())) {
                throw new ValidationException("EVENT_REPLAY_RANGE_INVALID",
                        "Replay range start must not be after its end");
            }
            return eventStore.range(instId, request.eventType(), request.from(), request.to());
        }
        throw new ValidationException("EVENT_REPLAY_SELECTION_REQUIRED",
                "Replay requires eventIds or a from/to range");
    }

    private static Instant parseInstant(String value, String field) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Instant.parse(value.trim());
        } catch (DateTimeParseException exception) {
            throw new ValidationException("EVENT_TIME_INVALID",
                    field + " must be an ISO-8601 instant: " + value, exception);
        }
    }

    private static EventViews.EventView view(EventRecord event) {
        return new EventViews.EventView(event.id(), event.instId(), event.orgId(),
                event.actorId(), event.actorName(), event.eventType(), event.aggregate(),
                event.aggregateId(), event.payload(), event.previousHash(), event.hash(),
                event.occurredDate());
    }

    private static EventViews.DeliveryView deliveryView(WebhookDelivery delivery) {
        return new EventViews.DeliveryView(delivery.id(), delivery.subscriptionId(),
                delivery.eventId(), delivery.status().name(), delivery.attempts(),
                delivery.lastError(), delivery.nextAttempt(), delivery.createdDate(),
                delivery.deliveredDate());
    }
}