package cn.tolim.brainid.communal.data.eventsourcing;

import java.time.Instant;

public record AggregateSnapshot(
        String aggregateType,
        String aggregateId,
        long version,
        String stateJson,
        Instant updateDate) {
}