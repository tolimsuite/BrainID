package cn.tolim.brainid.communal.captcha.store;

import java.time.Instant;
import java.util.Objects;

public record StoredAnswer(String digest, Instant expiresAt) {

    public StoredAnswer {
        if (digest == null || digest.isBlank()) {
            throw new IllegalArgumentException("digest must not be blank");
        }
        Objects.requireNonNull(expiresAt, "expiresAt must not be null");
    }
}