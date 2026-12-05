package cn.tolim.brainid.communal.data.eventsourcing;

import java.util.List;

public interface DomainEventRepository {

    long currentVersion(String aggregateType, String aggregateId);

    List<DomainEvent> load(String aggregateType, String aggregateId);

    List<DomainEvent> readAfter(String instId, long afterSeq, int limit);

    List<DomainEvent> readAggregate(String aggregateType, String aggregateId, long afterVersion);

    long maxSeq(String instId);

    long insert(DomainEvent event);

    List<DomainEvent> page(String instId, String aggregateType, String aggregateId,
                           String eventType, int limit, long offset);

    long count(String instId, String aggregateType, String aggregateId, String eventType);
}