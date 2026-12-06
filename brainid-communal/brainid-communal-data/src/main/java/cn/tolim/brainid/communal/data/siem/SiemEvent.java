package cn.tolim.brainid.communal.data.siem;

import java.time.Instant;

public record SiemEvent(
        String id,
        String instId,
        String orgId,
        String actorId,
        String actorName,
        String eventType,
        String aggregate,
        String aggregateId,
        String payload,
        Instant occurredDate) {
}