package cn.tolim.brainid.communal.data.eventsourcing;

import cn.tolim.brainid.communal.core.error.ValidationException;

import java.util.Map;

public record EventDraft(String eventType, String payloadJson, String metadataJson) {

    public EventDraft {
        if (eventType == null || eventType.isBlank()) {
            throw new ValidationException("EVENT_DRAFT_INVALID", "Event type is required");
        }
        if (payloadJson == null || payloadJson.isBlank()) {
            throw new ValidationException("EVENT_DRAFT_INVALID",
                    "Event payload is required for event type " + eventType);
        }
    }

    public static EventDraft of(String eventType, Map<String, Object> payload) {
        return new EventDraft(eventType, EventJson.write(payload), null);
    }

    public static EventDraft of(String eventType, Map<String, Object> payload,
                                Map<String, Object> metadata) {
        return new EventDraft(eventType, EventJson.write(payload), EventJson.write(metadata));
    }

    public static EventDraft ofJson(String eventType, String payloadJson) {
        return new EventDraft(eventType, payloadJson, null);
    }

    public static EventDraft ofJson(String eventType, String payloadJson, String metadataJson) {
        return new EventDraft(eventType, payloadJson, metadataJson);
    }
}