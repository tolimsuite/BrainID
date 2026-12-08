package cn.tolim.brainid.communal.captcha.store;

import java.time.Instant;
import java.util.Objects;

public record StoredTarget(int x, Instant expiresAt) {

    public StoredTarget {
        if (x < 0) {
            throw new IllegalArgumentException("x must not be negative: " + x);
        }
        Objects.requireNonNull(expiresAt, "expiresAt must not be null");
    }
}