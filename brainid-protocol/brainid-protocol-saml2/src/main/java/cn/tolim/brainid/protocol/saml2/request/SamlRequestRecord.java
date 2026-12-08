package cn.tolim.brainid.protocol.saml2.request;

import java.time.Instant;
import java.util.Objects;

public record SamlRequestRecord(
        String id,
        long clientId,
        String relayState,
        Instant expiresAt,
        Instant createdAt,
        Instant consumedAt) {

    public SamlRequestRecord {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("id must not be blank");
        }
        if (clientId <= 0) {
            throw new IllegalArgumentException("clientId must be positive but was " + clientId);
        }
        Objects.requireNonNull(expiresAt, "expiresAt must not be null");
        Objects.requireNonNull(createdAt, "createdAt must not be null");
    }
}