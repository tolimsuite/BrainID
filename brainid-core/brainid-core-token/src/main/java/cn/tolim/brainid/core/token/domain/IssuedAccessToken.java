package cn.tolim.brainid.core.token.domain;

import java.time.Instant;
import java.util.Objects;

public record IssuedAccessToken(String token, Instant expiresAt) {

    public IssuedAccessToken {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("token must not be blank");
        }
        Objects.requireNonNull(expiresAt, "expiresAt must not be null");
    }

    // the raw token is handed back once and must never reach logs
    @Override
    public String toString() {
        return "IssuedAccessToken[expiresAt=" + expiresAt + "]";
    }
}