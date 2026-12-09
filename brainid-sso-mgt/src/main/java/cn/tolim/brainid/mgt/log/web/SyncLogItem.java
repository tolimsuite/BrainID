package cn.tolim.brainid.mgt.log.web;

import java.time.Instant;

public record SyncLogItem(
        long id,
        Instant occurredAt,
        String provider,
        String triggerType,
        String status,
        int scanned,
        int provisioned,
        int skipped,
        int failed,
        long durationMs,
        String message) {
}