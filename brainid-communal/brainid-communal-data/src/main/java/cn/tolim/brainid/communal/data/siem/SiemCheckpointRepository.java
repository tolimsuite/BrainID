package cn.tolim.brainid.communal.data.siem;

import java.time.Instant;
import java.util.Optional;

public interface SiemCheckpointRepository {

    Optional<SiemCheckpoint> find(String instId, String targetId);

    void advance(String instId, String targetId, String eventId, Instant occurredDate);

    void deleteByTarget(String instId, String targetId);
}