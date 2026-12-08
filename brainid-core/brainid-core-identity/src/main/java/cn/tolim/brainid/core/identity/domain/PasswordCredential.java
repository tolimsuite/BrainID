package cn.tolim.brainid.core.identity.domain;

import java.time.Instant;

public record PasswordCredential(
        long accountId,
        String secretHash,
        Instant createdAt,
        Instant updatedAt,
        int version) {
}