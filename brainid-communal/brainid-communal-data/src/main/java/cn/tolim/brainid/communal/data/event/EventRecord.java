package cn.tolim.brainid.communal.data.event;

import java.time.Instant;

public record EventRecord(
        String id,
        Long seq,
        String instId,
        String orgId,
        String actorId,
        String actorName,
        String eventType,
        String aggregate,
        String aggregateId,
        String payload,
        String previousHash,
        String hash,
        Instant occurredDate) {
}