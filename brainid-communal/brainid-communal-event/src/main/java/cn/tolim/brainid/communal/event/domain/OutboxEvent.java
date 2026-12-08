package cn.tolim.brainid.communal.event.domain;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public record OutboxEvent(
        long id,
        String eventType,
        String aggregateType,
        String aggregateId,
        Map<String, Object> payload,
        OutboxStatus status,
        int attempts,
        Instant nextAttemptAt,
        Instant occurredAt,
        Instant createdAt,
        Instant updatedAt,
        int version) {

    public OutboxEvent {
        if (id <= 0) {
            throw new IllegalArgumentException("id must be positive");
        }
        if (eventType == null || eventType.isBlank()) {
            throw new IllegalArgumentException("eventType must not be blank");
        }
        if (payload == null) {
            throw new IllegalArgumentException("payload must not be null");
        }
        payload = Collections.unmodifiableMap(new LinkedHashMap<>(payload));
        if (status == null) {
            throw new IllegalArgumentException("status must not be null");
        }
        if (attempts < 0) {
            throw new IllegalArgumentException("attempts must not be negative");
        }
        if ((status == OutboxStatus.PUBLISHED || status == OutboxStatus.FAILED) && nextAttemptAt != null) {
            throw new IllegalArgumentException("nextAttemptAt must be null for a finished event");
        }
        if (occurredAt == null) {
            throw new IllegalArgumentException("occurredAt must not be null");
        }
        if (createdAt == null) {
            throw new IllegalArgumentException("createdAt must not be null");
        }
        if (updatedAt == null) {
            throw new IllegalArgumentException("updatedAt must not be null");
        }
        if (version < 0) {
            throw new IllegalArgumentException("version must not be negative");
        }
    }
}