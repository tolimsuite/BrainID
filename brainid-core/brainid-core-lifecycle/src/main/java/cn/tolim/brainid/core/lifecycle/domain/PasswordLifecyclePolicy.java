package cn.tolim.brainid.core.lifecycle.domain;

import java.time.Duration;

public record PasswordLifecyclePolicy(Duration maxAge, int historyLength) {

    public PasswordLifecyclePolicy {
        if (maxAge == null || maxAge.isZero() || maxAge.isNegative()) {
            throw new IllegalArgumentException("maxAge must be positive but was " + maxAge);
        }
        if (historyLength < 1) {
            throw new IllegalArgumentException("historyLength must be at least 1: " + historyLength);
        }
    }
}