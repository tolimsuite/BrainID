package cn.tolim.brainid.audit.repository;

import java.time.Instant;
import java.util.List;

import cn.tolim.brainid.audit.event.AuditOutcome;
import cn.tolim.brainid.communal.core.text.Texts;

public record AuditQuery(
        String actorId,
        String eventCode,
        AuditOutcome outcome,
        Instant from,
        Instant to,
        int limit,
        Integer offset,
        List<String> eventCodes,
        String keyword) {

    public static final int MIN_LIMIT = 1;
    public static final int MAX_LIMIT = 500;

    public AuditQuery {
        if (limit < MIN_LIMIT || limit > MAX_LIMIT) {
            throw new IllegalArgumentException(
                    "limit must be between " + MIN_LIMIT + " and " + MAX_LIMIT + " but was " + limit);
        }
        if (offset != null && offset < 0) {
            throw new IllegalArgumentException("offset must not be negative but was " + offset);
        }
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("from must not be after to");
        }
        eventCodes = eventCodes == null ? null : List.copyOf(eventCodes);
        keyword = Texts.blankToNull(keyword);
    }

    public AuditQuery(
            String actorId,
            String eventCode,
            AuditOutcome outcome,
            Instant from,
            Instant to,
            int limit) {
        this(actorId, eventCode, outcome, from, to, limit, null, null, null);
    }

    public AuditQuery(
            String actorId,
            String eventCode,
            AuditOutcome outcome,
            Instant from,
            Instant to,
            int limit,
            Integer offset) {
        this(actorId, eventCode, outcome, from, to, limit, offset, null, null);
    }
}