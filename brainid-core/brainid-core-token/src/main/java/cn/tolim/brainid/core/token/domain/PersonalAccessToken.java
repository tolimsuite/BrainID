package cn.tolim.brainid.core.token.domain;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

public record PersonalAccessToken(
        long id,
        long accountId,
        String name,
        String tokenHash,
        List<String> scopes,
        Instant expiresAt,
        Instant lastUsedAt,
        Instant revokedAt,
        int version,
        Instant createdAt) {

    public PersonalAccessToken {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        Objects.requireNonNull(tokenHash, "tokenHash must not be null");
        Objects.requireNonNull(scopes, "scopes must not be null");
        Objects.requireNonNull(expiresAt, "expiresAt must not be null");
        Objects.requireNonNull(createdAt, "createdAt must not be null");
        scopes = List.copyOf(scopes);
    }

    public boolean isActiveAt(Instant now) {
        return revokedAt == null && expiresAt.isAfter(now);
    }

    public PersonalAccessToken withLastUsedAt(Instant usedAt) {
        return new PersonalAccessToken(
                id, accountId, name, tokenHash, scopes, expiresAt, usedAt, revokedAt, version, createdAt);
    }

    // the token hash is credential material; keep it out of the generated record toString
    @Override
    public String toString() {
        return "PersonalAccessToken[id=" + id
                + ", accountId=" + accountId
                + ", name=" + name
                + ", scopes=" + scopes
                + ", expiresAt=" + expiresAt
                + ", lastUsedAt=" + lastUsedAt
                + ", revokedAt=" + revokedAt
                + ", version=" + version
                + ", createdAt=" + createdAt + "]";
    }
}