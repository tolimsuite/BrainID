package cn.tolim.brainid.communal.event.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.communal.event.domain.DomainEvent;
import cn.tolim.brainid.communal.event.domain.OutboxEvent;

public interface OutboxEventRepository {

    OutboxEvent append(DomainEvent event, Instant occurredAt);

    Optional<OutboxEvent> find(long id);

    List<OutboxEvent> findDue(Instant now, int limit);

    void markPublished(long id, Instant publishedAt);

    void markRetry(long id, int attempts, Instant nextAttemptAt, Instant updatedAt);

    void markFailed(long id, int attempts, Instant updatedAt);
}