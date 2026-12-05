package cn.tolim.brainid.communal.data.risk;

import java.time.Instant;

public final class RateLimitGuard {

    private final RateLimiter rateLimiter;

    public RateLimitGuard(RateLimiter rateLimiter) {
        this.rateLimiter = rateLimiter;
    }

    public RateLimitDecision check(RateLimitRule rule, String instId, String identity, Instant now) {
        long windowIndex = FixedWindow.windowIndex(now, rule.windowSeconds());
        String key = FixedWindow.key(rule.scope().name(), institutionOf(rule, instId), identity,
                windowIndex);
        long count = rateLimiter.increment(key, 1L, rule.windowSeconds());
        if (count > rule.limitCount()) {
            return new RateLimitDecision(false,
                    FixedWindow.retryAfterSeconds(now, rule.windowSeconds()));
        }
        return new RateLimitDecision(true, 0);
    }

    // A pre-authentication request has no session, so the rule owner scopes its counter.
    private static String institutionOf(RateLimitRule rule, String instId) {
        if (instId != null && !instId.isBlank()) {
            return instId;
        }
        if (rule.instId() == null || rule.instId().isBlank()) {
            throw new IllegalStateException(
                    "A rate limit rule must be owned by an institution: " + rule.name());
        }
        return rule.instId();
    }

    public record RateLimitDecision(boolean allowed, int retryAfterSeconds) {
    }
}