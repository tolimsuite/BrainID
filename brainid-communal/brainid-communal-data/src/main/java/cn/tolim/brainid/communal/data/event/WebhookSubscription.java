package cn.tolim.brainid.communal.data.event;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public record WebhookSubscription(
        String id,
        String instId,
        String name,
        String url,
        String secret,
        String eventTypes,
        int status,
        String createdBy,
        Instant createdDate) {

    public static final String ALL_EVENT_TYPES = "*";

    public static final int ACTIVE = 1;

    public boolean active() {
        return status == ACTIVE;
    }

    public boolean subscribesTo(String eventType) {
        for (String candidate : eventTypes.split(",")) {
            String type = candidate.trim();
            if (ALL_EVENT_TYPES.equals(type) || type.equalsIgnoreCase(eventType)) {
                return true;
            }
        }
        return false;
    }

    public List<String> eventTypeList() {
        List<String> types = new ArrayList<>();
        for (String candidate : eventTypes.split(",")) {
            String type = candidate.trim();
            if (!type.isEmpty()) {
                types.add(type);
            }
        }
        return types;
    }

    public static String joinEventTypes(List<String> eventTypes) {
        return String.join(",", eventTypes.stream().map(String::trim).toList());
    }
}