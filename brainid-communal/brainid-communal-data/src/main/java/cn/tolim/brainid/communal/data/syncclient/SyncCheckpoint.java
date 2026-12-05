package cn.tolim.brainid.communal.data.syncclient;

import java.time.Instant;

public record SyncCheckpoint(
        String id,
        String instId,
        String syncId,
        SyncCheckpointResource resource,
        String lastValue,
        Instant updateDate) {
}