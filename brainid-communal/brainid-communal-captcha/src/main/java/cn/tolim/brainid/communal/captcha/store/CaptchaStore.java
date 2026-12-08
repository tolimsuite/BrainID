package cn.tolim.brainid.communal.captcha.store;

import java.time.Duration;
import java.util.Optional;

import cn.tolim.brainid.communal.cache.store.Cache;
import cn.tolim.brainid.communal.cache.key.CacheKey;
import cn.tolim.brainid.communal.crypto.digest.Digests;

public final class CaptchaStore {

    private static final int KEY_VERSION = 1;

    private final Cache cache;
    private final Digests digests;
    private final Duration ttl;

    public CaptchaStore(Cache cache, Digests digests, Duration ttl) {
        this.cache = cache;
        this.digests = digests;
        this.ttl = ttl;
    }

    public void putAnswer(String challengeId, StoredAnswer answer) {
        cache.put(arithmeticKey(challengeId), answer, ttl);
    }

    public Optional<StoredAnswer> takeAnswer(String challengeId) {
        return cache.getAndDelete(arithmeticKey(challengeId), StoredAnswer.class);
    }

    public void putTarget(String challengeId, StoredTarget target) {
        cache.put(sliderKey(challengeId), target, ttl);
    }

    public Optional<StoredTarget> takeTarget(String challengeId) {
        return cache.getAndDelete(sliderKey(challengeId), StoredTarget.class);
    }

    private CacheKey arithmeticKey(String challengeId) {
        return CacheKey.versioned(KEY_VERSION, "captcha", "arithmetic_challenge", digests.sha256Hex(challengeId));
    }

    private CacheKey sliderKey(String challengeId) {
        return CacheKey.versioned(KEY_VERSION, "captcha", "slider_challenge", digests.sha256Hex(challengeId));
    }
}