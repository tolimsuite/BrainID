package cn.tolim.brainid.communal.event.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.communal.event.domain.DomainEvent;
import cn.tolim.brainid.communal.event.domain.OutboxEvent;
import cn.tolim.brainid.communal.event.domain.OutboxStatus;
import cn.tolim.brainid.communal.event.repository.OutboxEventRepository;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;

public final class MybatisOutboxEventRepository implements OutboxEventRepository {

    private final OutboxEventMapper events;

    public MybatisOutboxEventRepository(OutboxEventMapper events) {
        this.events = events;
    }

    @Override
    public OutboxEvent append(DomainEvent event, Instant occurredAt) {
        OutboxEventEntity entity = new OutboxEventEntity();
        entity.setEventType(event.eventType());
        entity.setAggregateType(event.aggregateType());
        entity.setAggregateId(event.aggregateId());
        entity.setPayload(event.payload());
        entity.setStatus(OutboxStatus.PENDING.name());
        entity.setAttempts(0);
        entity.setOccurredAt(occurredAt);
        entity.setCreatedAt(occurredAt);
        entity.setUpdatedAt(occurredAt);
        events.insert(entity);
        return toEvent(entity);
    }

    @Override
    public Optional<OutboxEvent> find(long id) {
        return Optional.ofNullable(events.selectById(id)).map(MybatisOutboxEventRepository::toEvent);
    }

    @Override
    public List<OutboxEvent> findDue(Instant now, int limit) {
        if (now == null) {
            throw new IllegalArgumentException("now must not be null");
        }
        if (limit < 1) {
            throw new IllegalArgumentException("limit must be positive");
        }
        return events.selectList(Wrappers.<OutboxEventEntity>lambdaQuery()
                        .eq(OutboxEventEntity::getStatus, OutboxStatus.PENDING.name())
                        .and(due -> due.isNull(OutboxEventEntity::getNextAttemptAt)
                                .or()
                                .le(OutboxEventEntity::getNextAttemptAt, now))
                        .orderByAsc(OutboxEventEntity::getOccurredAt)
                        .orderByAsc(OutboxEventEntity::getId)
                        .last("limit " + limit))
                .stream()
                .map(MybatisOutboxEventRepository::toEvent)
                .toList();
    }

    @Override
    public void markPublished(long id, Instant publishedAt) {
        events.markPublished(id, publishedAt);
    }

    @Override
    public void markRetry(long id, int attempts, Instant nextAttemptAt, Instant updatedAt) {
        events.markRetry(id, attempts, nextAttemptAt, updatedAt);
    }

    @Override
    public void markFailed(long id, int attempts, Instant updatedAt) {
        events.markFailed(id, attempts, updatedAt);
    }

    private static OutboxEvent toEvent(OutboxEventEntity entity) {
        return new OutboxEvent(
                entity.getId(),
                entity.getEventType(),
                entity.getAggregateType(),
                entity.getAggregateId(),
                entity.getPayload(),
                OutboxStatus.valueOf(entity.getStatus()),
                entity.getAttempts(),
                entity.getNextAttemptAt(),
                entity.getOccurredAt(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getVersion());
    }
}