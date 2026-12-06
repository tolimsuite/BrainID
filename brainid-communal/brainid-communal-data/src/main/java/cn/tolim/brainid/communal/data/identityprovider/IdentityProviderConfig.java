package cn.tolim.brainid.communal.data.identityprovider;

import java.time.Instant;

public record IdentityProviderConfig(
        String id,
        String instId,
        IdentityProviderType type,
        String endpoint,
        String apiKeyCiphertext,
        int timeoutSeconds,
        int status,
        String createdBy,
        Instant createdDate,
        String modifiedBy,
        Instant modifiedDate) {
}