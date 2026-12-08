package cn.tolim.brainid.core.identity.domain;

import java.time.Instant;

public record Account(
        long id,
        String loginName,
        String displayName,
        AccountStatus status,
        Instant createdAt,
        Instant updatedAt,
        int version) {
}