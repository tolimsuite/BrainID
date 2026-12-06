package cn.tolim.brainid.communal.authentication.core.session.policy;

import java.time.Instant;

public record SessionPolicyRecord(
        String id,
        String instId,
        int maxConcurrent,
        long idleTimeoutSeconds,
        long absoluteTimeoutSeconds,
        int status,
        String createdBy,
        Instant createdDate,
        String modifiedBy,
        Instant modifiedDate) {
}