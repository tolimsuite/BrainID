package cn.tolim.brainid.core.authn.lockout;

import java.time.Duration;

public record LockoutPolicy(int maxAttempts, Duration window) {

    public LockoutPolicy {
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("maxAttempts must be at least 1: " + maxAttempts);
        }
        if (window == null || window.isZero() || window.isNegative() || window.toMillis() < 1) {
            throw new IllegalArgumentException("window must be positive but was " + window);
        }
    }
}