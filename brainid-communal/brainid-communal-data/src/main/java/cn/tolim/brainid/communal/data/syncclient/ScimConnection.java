package cn.tolim.brainid.communal.data.syncclient;

import java.time.Instant;

public record ScimConnection(
        String id,
        String instId,
        String name,
        String endpoint,
        ScimAuthMode authMode,
        String token,
        String username,
        String password,
        boolean enabled,
        Instant lastRun,
        String status,
        String createdBy,
        Instant createdDate) {
}