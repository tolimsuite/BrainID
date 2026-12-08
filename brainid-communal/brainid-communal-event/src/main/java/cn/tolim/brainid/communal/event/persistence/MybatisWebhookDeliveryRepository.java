package cn.tolim.brainid.communal.event.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.communal.event.domain.WebhookDelivery;
import cn.tolim.brainid.communal.event.domain.WebhookDeliveryStatus;
import cn.tolim.brainid.communal.event.repository.WebhookDeliveryRepository;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;

public final class MybatisWebhookDeliveryRepository implements WebhookDeliveryRepository {

    private final WebhookDeliveryMapper deliveries;

    public MybatisWebhookDeliveryRepository(WebhookDeliveryMapper deliveries) {
        this.deliveries = deliveries;
    }

    @Override
    public WebhookDelivery append(long subscriptionId, long eventId, Instant createdAt) {
        WebhookDeliveryEntity entity = new WebhookDeliveryEntity();
        entity.setSubscriptionId(subscriptionId);
        entity.setEventId(eventId);
        entity.setStatus(WebhookDeliveryStatus.PENDING.name());
        entity.setAttempts(0);
        entity.setCreatedAt(createdAt);
        entity.setUpdatedAt(createdAt);
        deliveries.insert(entity);
        return toDelivery(entity);
    }

    @Override
    public Optional<WebhookDelivery> find(long id) {
        return Optional.ofNullable(deliveries.selectById(id)).map(MybatisWebhookDeliveryRepository::toDelivery);
    }

    @Override
    public List<WebhookDelivery> findDue(Instant now) {
        if (now == null) {
            throw new IllegalArgumentException("now must not be null");
        }
        return deliveries.selectList(Wrappers.<WebhookDeliveryEntity>lambdaQuery()
                        .in(WebhookDeliveryEntity::getStatus,
                                WebhookDeliveryStatus.PENDING.name(), WebhookDeliveryStatus.RETRYING.name())
                        .and(due -> due.isNull(WebhookDeliveryEntity::getNextAttemptAt)
                                .or()
                                .le(WebhookDeliveryEntity::getNextAttemptAt, now))
                        .orderByAsc(WebhookDeliveryEntity::getId))
                .stream()
                .map(MybatisWebhookDeliveryRepository::toDelivery)
                .toList();
    }

    @Override
    public void markSucceeded(long id, int attempts, Instant completedAt) {
        deliveries.markSucceeded(id, attempts, completedAt);
    }

    @Override
    public void markRetry(long id, int attempts, String lastError, Instant nextAttemptAt, Instant updatedAt) {
        deliveries.markRetry(id, attempts, lastError, nextAttemptAt, updatedAt);
    }

    @Override
    public void markFailed(long id, int attempts, String lastError, Instant updatedAt) {
        deliveries.markFailed(id, attempts, lastError, updatedAt);
    }

    private static WebhookDelivery toDelivery(WebhookDeliveryEntity entity) {
        return new WebhookDelivery(
                entity.getId(),
                entity.getSubscriptionId(),
                entity.getEventId(),
                WebhookDeliveryStatus.valueOf(entity.getStatus()),
                entity.getAttempts(),
                entity.getLastError(),
                entity.getNextAttemptAt(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getVersion());
    }
}