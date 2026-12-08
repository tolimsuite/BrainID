package cn.tolim.brainid.communal.ratelimit.replay;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import cn.tolim.brainid.communal.cache.store.Cache;
import cn.tolim.brainid.communal.cache.key.CacheKey;
import cn.tolim.brainid.communal.crypto.digest.Digests;

public final class ReplayGuard {

    private static final int KEY_VERSION = 1;

    private final Cache cache;
    private final Digests digests;
    private final Clock clock;

    public ReplayGuard(Cache cache, Digests digests, Clock clock) {
        this.cache = cache;
        this.digests = digests;
        this.clock = clock;
    }

    public boolean accept(String nonce, Instant timestamp, Duration window) {
        if (nonce == null || nonce.isBlank()) {
            throw new IllegalArgumentException("nonce must not be blank");
        }
        if (timestamp == null) {
            throw new IllegalArgumentException("timestamp must not be null");
        }
        if (window == null || window.isZero() || window.isNegative() || window.toMillis() < 1) {
            throw new IllegalArgumentException("window must be positive but was " + window);
        }
        Instant now = clock.instant();
        if (Duration.between(timestamp, now).abs().compareTo(window) > 0) {
            return false;
        }
        return cache.putIfAbsent(nonceKey(nonce), Boolean.TRUE, window);
    }

    private CacheKey nonceKey(String nonce) {
        return CacheKey.versioned(KEY_VERSION, "ratelimit", "replay_nonce", digests.sha256Hex(nonce));
    }
}