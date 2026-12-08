package cn.tolim.brainid.core.authn.mfa;

import java.time.Duration;

public record VerificationCodePolicy(int digits, Duration ttl) {

    public VerificationCodePolicy {
        if (digits < 4 || digits > 10) {
            throw new IllegalArgumentException("digits must be between 4 and 10: " + digits);
        }
        if (ttl == null || ttl.isZero() || ttl.isNegative() || ttl.toMillis() < 1) {
            throw new IllegalArgumentException("ttl must be positive but was " + ttl);
        }
    }
}