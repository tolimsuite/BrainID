package cn.tolim.brainid.communal.data.event;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class AuditEventPublisher {

    private final EventStore eventStore;
    private final WebhookSubscriptionRepository subscriptionRepository;
    private final Deliveries deliveries;
    private final boolean webhookEnabled;

    public AuditEventPublisher(EventStore eventStore,
                               WebhookSubscriptionRepository subscriptionRepository,
                               Deliveries deliveries,
                               @Value("${brainid.webhook.enabled:true}") boolean webhookEnabled) {
        this.eventStore = eventStore;
        this.subscriptionRepository = subscriptionRepository;
        this.deliveries = deliveries;
        this.webhookEnabled = webhookEnabled;
    }

    public EventRecord publish(String instId, String orgId, String actorId, String actorName,
                               String eventType, String aggregate, String aggregateId,
                               Map<String, Object> payload) {
        EventRecord event = eventStore.append(instId, orgId, actorId, actorName, eventType,
                aggregate, aggregateId, payload);
        if (webhookEnabled) {
            deliveries.enqueue(event, subscriptionRepository.active(instId));
        }
        return event;
    }
}