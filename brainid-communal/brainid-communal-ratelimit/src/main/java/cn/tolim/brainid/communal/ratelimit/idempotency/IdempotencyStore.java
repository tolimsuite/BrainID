package cn.tolim.brainid.communal.ratelimit.idempotency;

import java.time.Duration;

import cn.tolim.brainid.communal.cache.store.Cache;
import cn.tolim.brainid.communal.cache.key.CacheKey;
import cn.tolim.brainid.communal.crypto.digest.Digests;

public final class IdempotencyStore {

    private static final int KEY_VERSION = 1;

    private final Cache cache;
    private final Digests digests;

    public IdempotencyStore(Cache cache, Digests digests) {
        this.cache = cache;
        this.digests = digests;
    }

    public boolean claim(String key, Duration ttl) {
        requireKey(key);
        requirePositiveTtl(ttl);
        return cache.putIfAbsent(claimKey(key), Boolean.TRUE, ttl);
    }

    public void release(String key) {
        requireKey(key);
        cache.delete(claimKey(key));
    }

    private CacheKey claimKey(String key) {
        return CacheKey.versioned(KEY_VERSION, "ratelimit", "idempotency_claim", digests.sha256Hex(key));
    }

    private static void requireKey(String key) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("key must not be blank");
        }
    }

    private static void requirePositiveTtl(Duration ttl) {
        if (ttl == null || ttl.isZero() || ttl.isNegative() || ttl.toMillis() < 1) {
            throw new IllegalArgumentException("ttl must be positive but was " + ttl);
        }
    }
}