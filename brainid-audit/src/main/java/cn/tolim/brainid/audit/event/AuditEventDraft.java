package cn.tolim.brainid.audit.event;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;

public record AuditEventDraft(
        Instant occurredAt,
        String traceId,
        String actorId,
        String tenantId,
        String eventCode,
        String targetType,
        String targetId,
        AuditOutcome outcome,
        Map<String, Object> details) {

    public AuditEventDraft {
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
        if (eventCode == null || eventCode.isBlank()) {
            throw new IllegalArgumentException("eventCode must not be blank");
        }
        Objects.requireNonNull(outcome, "outcome must not be null");
        details = details == null ? Map.of() : Map.copyOf(details);
    }
}