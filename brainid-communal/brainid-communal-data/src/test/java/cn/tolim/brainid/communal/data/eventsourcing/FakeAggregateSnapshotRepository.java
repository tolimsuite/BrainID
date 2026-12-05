package cn.tolim.brainid.communal.data.eventsourcing;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

final class FakeAggregateSnapshotRepository implements AggregateSnapshotRepository {

    private static final Instant STORED_AT = Instant.parse("2026-02-01T10:00:00Z");

    private final Map<String, AggregateSnapshot> snapshots = new HashMap<>();

    @Override
    public Optional<AggregateSnapshot> find(String aggregateType, String aggregateId) {
        return Optional.ofNullable(snapshots.get(key(aggregateType, aggregateId)));
    }

    @Override
    public void save(String aggregateType, String aggregateId, long version, String stateJson) {
        snapshots.put(key(aggregateType, aggregateId),
                new AggregateSnapshot(aggregateType, aggregateId, version, stateJson, STORED_AT));
    }

    private static String key(String aggregateType, String aggregateId) {
        return aggregateType + '\u0000' + aggregateId;
    }
}