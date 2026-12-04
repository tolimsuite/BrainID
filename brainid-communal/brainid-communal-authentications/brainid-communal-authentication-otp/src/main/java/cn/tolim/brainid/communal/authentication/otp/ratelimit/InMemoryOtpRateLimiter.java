package cn.tolim.brainid.communal.authentication.otp.ratelimit;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public class InMemoryOtpRateLimiter implements OtpRateLimiter {

    protected static final Cache<String, Counter> counters =
            Caffeine.newBuilder()
                    .expireAfterWrite(10, TimeUnit.MINUTES)
                    .build();

    @Override
    public boolean tryAcquire(String scope, String key, int maxAttempts, int windowSeconds) {
        long now = System.currentTimeMillis();
        Counter counter = counters.get(cacheKey(scope, key), ignored -> new Counter(windowSeconds));
        if (counter.expiresAt() <= now) {
            counter = new Counter(windowSeconds);
            counters.put(cacheKey(scope, key), counter);
        }
        return counter.count().incrementAndGet() <= maxAttempts;
    }

    @Override
    public void reset(String scope, String key) {
        counters.invalidate(cacheKey(scope, key));
    }

    private String cacheKey(String scope, String key) {
        return scope + ":" + key;
    }

    private record Counter(AtomicInteger count, long expiresAt) {
        Counter(int windowSeconds) {
            this(new AtomicInteger(), System.currentTimeMillis() + windowSeconds * 1000L);
        }
    }
}
