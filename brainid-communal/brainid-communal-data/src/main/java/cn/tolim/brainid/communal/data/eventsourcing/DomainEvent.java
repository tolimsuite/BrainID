package cn.tolim.brainid.communal.data.eventsourcing;

import java.time.Instant;

public record DomainEvent(
        String id,
        long seq,
        String instId,
        String aggregateType,
        String aggregateId,
        long aggregateVersion,
        String eventType,
        String payloadJson,
        String metadataJson,
        String actorId,
        String actorName,
        Instant occurredDate) {

    public DomainEvent withSeq(long assignedSeq) {
        return new DomainEvent(id, assignedSeq, instId, aggregateType, aggregateId,
                aggregateVersion, eventType, payloadJson, metadataJson, actorId, actorName,
                occurredDate);
    }
}