package cn.tolim.brainid.core.token.repository;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

public record NewRefreshToken(
        String tokenHash,
        String familyId,
        String subjectId,
        String clientId,
        List<String> scopes,
        Instant expiresAt,
        String rotatedFromHash,
        Instant createdAt) {

    public NewRefreshToken {
        Objects.requireNonNull(tokenHash, "tokenHash must not be null");
        Objects.requireNonNull(familyId, "familyId must not be null");
        Objects.requireNonNull(subjectId, "subjectId must not be null");
        Objects.requireNonNull(scopes, "scopes must not be null");
        Objects.requireNonNull(expiresAt, "expiresAt must not be null");
        Objects.requireNonNull(createdAt, "createdAt must not be null");
        scopes = List.copyOf(scopes);
    }

    // the token hash is credential material; keep it out of the generated record toString
    @Override
    public String toString() {
        return "NewRefreshToken[familyId=" + familyId
                + ", subjectId=" + subjectId
                + ", clientId=" + clientId
                + ", scopes=" + scopes
                + ", expiresAt=" + expiresAt
                + ", createdAt=" + createdAt + "]";
    }
}