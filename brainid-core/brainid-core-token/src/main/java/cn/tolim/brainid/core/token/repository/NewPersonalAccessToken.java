package cn.tolim.brainid.core.token.repository;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

public record NewPersonalAccessToken(
        long accountId,
        String name,
        String tokenHash,
        List<String> scopes,
        Instant expiresAt,
        Instant createdAt) {

    public NewPersonalAccessToken {
        Objects.requireNonNull(name, "name must not be null");
        Objects.requireNonNull(tokenHash, "tokenHash must not be null");
        Objects.requireNonNull(scopes, "scopes must not be null");
        Objects.requireNonNull(expiresAt, "expiresAt must not be null");
        Objects.requireNonNull(createdAt, "createdAt must not be null");
        scopes = List.copyOf(scopes);
    }

    // the token hash is credential material; keep it out of the generated record toString
    @Override
    public String toString() {
        return "NewPersonalAccessToken[accountId=" + accountId
                + ", name=" + name
                + ", scopes=" + scopes
                + ", expiresAt=" + expiresAt
                + ", createdAt=" + createdAt + "]";
    }
}