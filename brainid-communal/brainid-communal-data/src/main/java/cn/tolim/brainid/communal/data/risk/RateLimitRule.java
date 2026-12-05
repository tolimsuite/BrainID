package cn.tolim.brainid.communal.data.risk;

import java.time.Instant;

public record RateLimitRule(
        String id,
        String instId,
        String name,
        RateLimitScope scope,
        int limitCount,
        int windowSeconds,
        int status,
        String createdBy,
        Instant createdDate) {
}