package cn.tolim.brainid.core.lifecycle.domain;

import java.time.Instant;
import java.util.Objects;

public record IssuedToken(String rawToken, Instant expiresAt) {

    public IssuedToken {
        if (rawToken == null || rawToken.isBlank()) {
            throw new IllegalArgumentException("rawToken must not be blank");
        }
        Objects.requireNonNull(expiresAt, "expiresAt must not be null");
    }

    // the raw token is handed back once and must never reach logs
    @Override
    public String toString() {
        return "IssuedToken[expiresAt=" + expiresAt + "]";
    }
}