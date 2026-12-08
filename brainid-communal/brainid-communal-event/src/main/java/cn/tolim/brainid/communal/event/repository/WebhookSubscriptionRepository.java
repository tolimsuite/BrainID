package cn.tolim.brainid.communal.event.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.communal.event.domain.WebhookSubscription;

public interface WebhookSubscriptionRepository {

    WebhookSubscription create(String url, String secretKeyId, List<String> eventTypes, Instant createdAt);

    Optional<WebhookSubscription> find(long id);

    List<WebhookSubscription> listActiveFor(String eventType);

    boolean disable(long id, Instant disabledAt);
}