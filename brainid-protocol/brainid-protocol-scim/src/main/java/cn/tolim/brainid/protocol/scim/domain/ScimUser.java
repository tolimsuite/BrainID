package cn.tolim.brainid.protocol.scim.domain;

import java.time.Instant;

public record ScimUser(
        long accountId,
        String userName,
        String displayName,
        boolean active,
        String externalId,
        int version,
        Instant createdAt,
        Instant updatedAt) {
}