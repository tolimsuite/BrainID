package cn.tolim.brainid.core.token.domain;

import java.time.Instant;
import java.util.Objects;

public record IssuedRefreshToken(String rawToken, String familyId, Instant expiresAt) {

    public IssuedRefreshToken {
        if (rawToken == null || rawToken.isBlank()) {
            throw new IllegalArgumentException("rawToken must not be blank");
        }
        if (familyId == null || familyId.isBlank()) {
            throw new IllegalArgumentException("familyId must not be blank");
        }
        Objects.requireNonNull(expiresAt, "expiresAt must not be null");
    }

    // the raw token is handed back once and must never reach logs
    @Override
    public String toString() {
        return "IssuedRefreshToken[familyId=" + familyId + ", expiresAt=" + expiresAt + "]";
    }
}