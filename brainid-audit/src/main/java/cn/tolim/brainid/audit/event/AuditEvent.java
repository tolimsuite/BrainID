package cn.tolim.brainid.audit.event;

import java.time.Instant;
import java.util.Map;

public record AuditEvent(
        long id,
        Instant occurredAt,
        String traceId,
        String actorId,
        String tenantId,
        String eventCode,
        String targetType,
        String targetId,
        AuditOutcome outcome,
        Map<String, Object> details) {
}