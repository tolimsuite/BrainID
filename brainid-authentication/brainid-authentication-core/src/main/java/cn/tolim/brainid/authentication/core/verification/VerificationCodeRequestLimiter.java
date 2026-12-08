package cn.tolim.brainid.authentication.core.verification;

import cn.tolim.brainid.authentication.core.domain.CodeChannel;
import cn.tolim.brainid.authentication.core.error.VerificationCodeThrottledException;
import cn.tolim.brainid.communal.cache.key.CacheKey;
import cn.tolim.brainid.communal.cache.store.Cache;
import cn.tolim.brainid.communal.crypto.digest.Digests;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.ratelimit.limit.RateLimitPolicy;
import cn.tolim.brainid.communal.ratelimit.limit.RateLimiter;

// the permit is claimed before the subject is resolved so bound and unbound subjects take the same cache path
public final class VerificationCodeRequestLimiter {

    private static final int KEY_VERSION = 1;
    private static final String REQUEST_BUCKET = "authentication:verification_code_request";

    private final Cache cache;
    private final Digests digests;
    private final RateLimiter rateLimiter;
    private final VerificationCodeProperties properties;

    public VerificationCodeRequestLimiter(
            Cache cache, CryptoFacade cryptoFacade, VerificationCodeProperties properties) {
        this.cache = cache;
        this.digests = cryptoFacade.digests();
        this.rateLimiter = new RateLimiter(cache, cryptoFacade.digests());
        this.properties = properties;
    }

    public void acquire(CodeChannel channel, String normalizedSubject) {
        RateLimitPolicy window = new RateLimitPolicy(properties.maxRequests(), properties.requestWindow());
        String bucket = REQUEST_BUCKET + ":" + channel.provider() + ":" + normalizedSubject;
        if (!rateLimiter.tryAcquire(bucket, window)) {
            throw new VerificationCodeThrottledException();
        }
        boolean claimed = cache.putIfAbsent(
                cooldownKey(channel, normalizedSubject), Boolean.TRUE, properties.resendCooldown());
        if (!claimed) {
            throw new VerificationCodeThrottledException();
        }
    }

    private CacheKey cooldownKey(CodeChannel channel, String normalizedSubject) {
        return CacheKey.versioned(
                KEY_VERSION,
                "authentication",
                "code_cooldown",
                channel.provider(),
                digests.sha256Hex(normalizedSubject));
    }
}