package cn.tolim.brainid.mgt.log.web;

import java.time.Instant;
import java.util.Map;

public record AuditLogItem(
        long id,
        Instant occurredAt,
        String actorId,
        String actorName,
        String eventCode,
        String targetType,
        String targetId,
        String targetName,
        String outcome,
        Map<String, Object> details) {
}