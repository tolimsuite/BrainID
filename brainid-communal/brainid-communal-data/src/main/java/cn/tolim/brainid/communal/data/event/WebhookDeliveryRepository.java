package cn.tolim.brainid.communal.data.event;

import java.time.Instant;
import java.util.List;

public interface WebhookDeliveryRepository {

    void insert(WebhookDelivery delivery);

    List<WebhookDelivery> claimDue(Instant now, int limit);

    int releaseExpiredClaims(Instant now);

    List<WebhookDelivery> pageByEvent(String instId, String eventId, int limit, int offset);

    long countByEvent(String instId, String eventId);

    void markDelivered(String id, Instant deliveredAt);

    void markFailed(String id, int attempts, String lastError, Instant nextAttempt);

    void markDead(String id, int attempts, String lastError);
}