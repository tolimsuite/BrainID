package cn.tolim.brainid.core.token.domain;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

public record RefreshToken(
        long id,
        String tokenHash,
        String familyId,
        String subjectId,
        String clientId,
        List<String> scopes,
        Instant expiresAt,
        String rotatedFromHash,
        Instant usedAt,
        Instant revokedAt,
        int version,
        Instant createdAt) {

    public RefreshToken {
        Objects.requireNonNull(tokenHash, "tokenHash must not be null");
        Objects.requireNonNull(familyId, "familyId must not be null");
        Objects.requireNonNull(subjectId, "subjectId must not be null");
        Objects.requireNonNull(scopes, "scopes must not be null");
        Objects.requireNonNull(expiresAt, "expiresAt must not be null");
        Objects.requireNonNull(createdAt, "createdAt must not be null");
        scopes = List.copyOf(scopes);
    }

    public RefreshTokenStatus statusAt(Instant now) {
        if (usedAt != null) {
            return RefreshTokenStatus.USED;
        }
        if (revokedAt != null) {
            return RefreshTokenStatus.REVOKED;
        }
        return expiresAt.isAfter(now) ? RefreshTokenStatus.ACTIVE : RefreshTokenStatus.EXPIRED;
    }

    // the token hash is credential material; keep it out of the generated record toString
    @Override
    public String toString() {
        return "RefreshToken[id=" + id
                + ", familyId=" + familyId
                + ", subjectId=" + subjectId
                + ", clientId=" + clientId
                + ", scopes=" + scopes
                + ", expiresAt=" + expiresAt
                + ", usedAt=" + usedAt
                + ", revokedAt=" + revokedAt
                + ", version=" + version
                + ", createdAt=" + createdAt + "]";
    }
}