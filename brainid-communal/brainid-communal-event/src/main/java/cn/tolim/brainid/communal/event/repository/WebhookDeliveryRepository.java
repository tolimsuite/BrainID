package cn.tolim.brainid.communal.event.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.communal.event.domain.WebhookDelivery;

public interface WebhookDeliveryRepository {

    WebhookDelivery append(long subscriptionId, long eventId, Instant createdAt);

    Optional<WebhookDelivery> find(long id);

    List<WebhookDelivery> findDue(Instant now);

    void markSucceeded(long id, int attempts, Instant completedAt);

    void markRetry(long id, int attempts, String lastError, Instant nextAttemptAt, Instant updatedAt);

    void markFailed(long id, int attempts, String lastError, Instant updatedAt);
}