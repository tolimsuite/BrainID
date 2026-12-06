package cn.tolim.brainid.communal.data.idm.privacy;

import java.time.Instant;
import java.util.List;

public record AuditSummary(
        long totalEvents,
        Instant lastOccurredDate,
        List<TypeCount> eventTypes) {

    public record TypeCount(String eventType, long count) {
    }
}