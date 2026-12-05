package cn.tolim.brainid.communal.data.eventsourcing;

import java.util.HashMap;
import java.util.Map;

final class FakeProjectionCheckpointRepository implements ProjectionCheckpointRepository {

    private final Map<String, Long> positions = new HashMap<>();

    @Override
    public long position(String projector, String instId) {
        return positions.getOrDefault(key(projector, instId), 0L);
    }

    @Override
    public void save(String projector, String instId, long position) {
        positions.merge(key(projector, instId), position, Math::max);
    }

    private static String key(String projector, String instId) {
        return projector + '\u0000' + instId;
    }
}