package cn.tolim.brainid.communal.data.eventsourcing;

import java.util.Optional;

public interface AggregateSnapshotRepository {

    Optional<AggregateSnapshot> find(String aggregateType, String aggregateId);

    void save(String aggregateType, String aggregateId, long version, String stateJson);
}