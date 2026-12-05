package cn.tolim.brainid.communal.data.risk;

import java.time.Instant;

public record Quota(
        String id,
        String instId,
        String quotaKey,
        long maxValue,
        int status,
        String createdBy,
        Instant createdDate) {
}