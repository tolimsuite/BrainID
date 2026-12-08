package cn.tolim.brainid.communal.event.domain;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public record DomainEvent(String eventType, String aggregateType, String aggregateId, Map<String, Object> payload) {

    public DomainEvent {
        if (eventType == null || eventType.isBlank()) {
            throw new IllegalArgumentException("eventType must not be blank");
        }
        if (payload == null) {
            throw new IllegalArgumentException("payload must not be null");
        }
        payload = Collections.unmodifiableMap(new LinkedHashMap<>(payload));
    }
}