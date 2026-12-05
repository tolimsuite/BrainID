package cn.tolim.brainid.communal.data.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class Deliveries {

    private static final Logger LOGGER = LoggerFactory.getLogger(Deliveries.class);

    private static final int DISPATCH_BATCH = 50;

    private final WebhookDeliveryRepository deliveryRepository;
    private final WebhookSubscriptionRepository subscriptionRepository;
    private final EventRepository eventRepository;
    private final WebhookSender sender;
    private final Clock clock;

    public Deliveries(WebhookDeliveryRepository deliveryRepository,
                      WebhookSubscriptionRepository subscriptionRepository,
                      EventRepository eventRepository,
                      WebhookSender sender,
                      Clock clock) {
        this.deliveryRepository = deliveryRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.eventRepository = eventRepository;
        this.sender = sender;
        this.clock = clock;
    }

    public List<WebhookDelivery> enqueue(EventRecord event,
                                         List<WebhookSubscription> subscriptions) {
        Instant now = clock.instant();
        List<WebhookDelivery> created = new ArrayList<>();
        for (WebhookSubscription subscription : subscriptions) {
            if (!subscription.subscribesTo(event.eventType())) {
                continue;
            }
            WebhookDelivery delivery = new WebhookDelivery(UUID.randomUUID().toString(),
                    event.instId(), subscription.id(), event.id(), DeliveryStatus.PENDING, 0,
                    null, now, now, null);
            deliveryRepository.insert(delivery);
            created.add(delivery);
        }
        return created;
    }

    public int dispatchDue() {
        Instant now = clock.instant();
        deliveryRepository.releaseExpiredClaims(now);
        int processed = 0;
        for (WebhookDelivery delivery : deliveryRepository.claimDue(now, DISPATCH_BATCH)) {
            deliver(delivery, now);
            processed++;
        }
        return processed;
    }

    public EventPage<WebhookDelivery> pageByEvent(String instId, String eventId,
                                                  Integer page, Integer size) {
        int pageNumber = EventPage.pageNumber(page);
        int pageSize = EventPage.pageSize(size);
        long total = deliveryRepository.countByEvent(instId, eventId);
        List<WebhookDelivery> rows = deliveryRepository.pageByEvent(instId, eventId, pageSize,
                (pageNumber - 1) * pageSize);
        return new EventPage<>(pageNumber, pageSize, total, rows);
    }

    private void deliver(WebhookDelivery delivery, Instant now) {
        WebhookSubscription subscription =
                subscriptionRepository.findById(delivery.instId(), delivery.subscriptionId());
        EventRecord event = eventRepository.findById(delivery.instId(), delivery.eventId());
        if (subscription == null || !subscription.active() || event == null) {
            deliveryRepository.markDead(delivery.id(), delivery.attempts(),
                    "subscription or event is not available");
            return;
        }
        String body = WebhookPayload.body(event);
        WebhookSender.Result result = sender.post(URI.create(subscription.url()),
                event.eventType(), body, WebhookSignature.sign(subscription.secret(), body));
        if (result.delivered()) {
            deliveryRepository.markDelivered(delivery.id(), now);
            return;
        }
        DeliveryRetry.Outcome outcome = DeliveryRetry.afterFailure(delivery.attempts(), now);
        if (outcome.status() == DeliveryStatus.DEAD) {
            deliveryRepository.markDead(delivery.id(), outcome.attempts(), result.error());
        } else {
            deliveryRepository.markFailed(delivery.id(), outcome.attempts(), result.error(),
                    outcome.nextAttempt());
        }
        LOGGER.info("Webhook delivery failed: deliveryId={}, subscriptionId={}, attempts={},"
                        + " status={}, error={}",
                delivery.id(), delivery.subscriptionId(), outcome.attempts(),
                outcome.status(), result.error());
    }
}