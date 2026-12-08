package cn.tolim.brainid.authentication.core.verification;

import java.time.Instant;
import java.util.Objects;

public record VerificationCodeEntry(String digest, Instant expiresAt, int failedAttempts) {

    public VerificationCodeEntry {
        if (digest == null || digest.isBlank()) {
            throw new IllegalArgumentException("digest must not be blank");
        }
        Objects.requireNonNull(expiresAt, "expiresAt must not be null");
        if (failedAttempts < 0) {
            throw new IllegalArgumentException("failedAttempts must not be negative but was " + failedAttempts);
        }
    }
}