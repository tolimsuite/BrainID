package cn.tolim.brainid.communal.event.domain;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

public record WebhookSubscription(
        long id,
        String url,
        String secretKeyId,
        Set<String> eventTypes,
        WebhookSubscriptionStatus status,
        Instant createdAt,
        Instant updatedAt,
        int version) {

    public WebhookSubscription {
        if (id <= 0) {
            throw new IllegalArgumentException("id must be positive");
        }
        if (url == null || url.isBlank()) {
            throw new IllegalArgumentException("url must not be blank");
        }
        if (secretKeyId == null || secretKeyId.isBlank()) {
            throw new IllegalArgumentException("secretKeyId must not be blank");
        }
        if (eventTypes == null || eventTypes.isEmpty()) {
            throw new IllegalArgumentException("eventTypes must not be empty");
        }
        for (String eventType : eventTypes) {
            if (eventType == null || eventType.isBlank()) {
                throw new IllegalArgumentException("eventTypes must not contain blank values");
            }
        }
        eventTypes = Collections.unmodifiableSet(new LinkedHashSet<>(eventTypes));
        if (status == null) {
            throw new IllegalArgumentException("status must not be null");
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