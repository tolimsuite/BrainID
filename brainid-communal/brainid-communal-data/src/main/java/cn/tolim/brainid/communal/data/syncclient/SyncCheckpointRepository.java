package cn.tolim.brainid.communal.data.syncclient;

import java.time.Instant;
import java.util.List;

public interface SyncCheckpointRepository {

    List<SyncCheckpoint> list(String instId, String syncId);

    SyncCheckpoint find(String instId, String syncId, SyncCheckpointResource resource);

    void save(String instId, String syncId, SyncCheckpointResource resource,
              String lastValue, Instant updatedAt);

    boolean delete(String instId, String syncId, SyncCheckpointResource resource);
}