package cn.tolim.brainid.communal.data.risk;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public class InMemoryFixedWindowRateLimiter implements RateLimiter {

    private static final int PURGE_THRESHOLD = 10_000;

    private final Map<String, WindowCounter> counters = new ConcurrentHashMap<>();

    @Override
    public long increment(String key, long amount, int windowSeconds) {
        long now = System.currentTimeMillis();
        purgeExpired(now);
        long expiresAt = now + windowSeconds * 1000L;
        WindowCounter counter = counters.compute(key, (ignored, existing) ->
                existing == null || existing.expiresAtMillis() <= now
                        ? new WindowCounter(expiresAt) : existing);
        return counter.count().addAndGet(amount);
    }

    // Unbounded identity cardinality would leak memory without an opportunistic purge.
    private void purgeExpired(long now) {
        if (counters.size() <= PURGE_THRESHOLD) {
            return;
        }
        counters.entrySet().removeIf(entry -> entry.getValue().expiresAtMillis() <= now);
    }

    private record WindowCounter(AtomicLong count, long expiresAtMillis) {

        WindowCounter(long expiresAtMillis) {
            this(new AtomicLong(), expiresAtMillis);
        }
    }
}