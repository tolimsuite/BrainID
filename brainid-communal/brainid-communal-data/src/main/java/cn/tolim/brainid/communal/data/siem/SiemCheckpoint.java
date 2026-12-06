package cn.tolim.brainid.communal.data.siem;

import java.time.Instant;

public record SiemCheckpoint(
        String id,
        String instId,
        String targetId,
        String lastEventId,
        Instant lastCreatedDate) {
}