package cn.tolim.brainid.communal.ratelimit.limit;

import cn.tolim.brainid.communal.cache.store.Cache;
import cn.tolim.brainid.communal.cache.key.CacheKey;
import cn.tolim.brainid.communal.crypto.digest.Digests;

public final class RateLimiter {

    private static final int KEY_VERSION = 1;

    private final Cache cache;
    private final Digests digests;

    public RateLimiter(Cache cache, Digests digests) {
        this.cache = cache;
        this.digests = digests;
    }

    public boolean tryAcquire(String key, RateLimitPolicy policy) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("key must not be blank");
        }
        if (policy == null) {
            throw new IllegalArgumentException("policy must not be null");
        }
        long count = cache.increment(bucketKey(key), 1, policy.window());
        return count <= policy.limit();
    }

    private CacheKey bucketKey(String key) {
        return CacheKey.versioned(KEY_VERSION, "ratelimit", "bucket", digests.sha256Hex(key));
    }
}