package cn.tolim.brainid.core.identity.domain;

import java.time.Instant;

import cn.tolim.brainid.core.identity.external.ExternalIdentity;

public record IdentityBinding(
        long id,
        long accountId,
        ExternalIdentity identity,
        Instant createdAt,
        Instant updatedAt,
        int version) {
}