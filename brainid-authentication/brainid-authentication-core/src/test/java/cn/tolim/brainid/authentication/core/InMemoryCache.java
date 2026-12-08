package cn.tolim.brainid.authentication.core;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import cn.tolim.brainid.communal.cache.key.CacheKey;
import cn.tolim.brainid.communal.cache.store.Cache;

public final class InMemoryCache implements Cache {

    private final Clock clock;
    private final Map<String, Entry> entries = new ConcurrentHashMap<>();

    public InMemoryCache(Clock clock) {
        this.clock = clock;
    }

    @Override
    public <T> Optional<T> get(CacheKey key, Class<T> type) {
        return live(key).map(entry -> type.cast(entry.value()));
    }

    @Override
    public void put(CacheKey key, Object value, Duration ttl) {
        requirePositiveTtl(ttl);
        entries.put(key.value(), new Entry(value, clock.instant().plus(ttl)));
    }

    @Override
    public boolean putIfAbsent(CacheKey key, Object value, Duration ttl) {
        requirePositiveTtl(ttl);
        if (live(key).isPresent()) {
            return false;
        }
        entries.put(key.value(), new Entry(value, clock.instant().plus(ttl)));
        return true;
    }

    @Override
    public synchronized long increment(CacheKey key, long delta, Duration ttl) {
        requirePositiveTtl(ttl);
        Optional<Entry> existing = live(key);
        long updated = (existing.isPresent() ? (Long) existing.get().value() : 0L) + delta;
        Instant expiresAt = existing.map(Entry::expiresAt).orElseGet(() -> clock.instant().plus(ttl));
        entries.put(key.value(), new Entry(updated, expiresAt));
        return updated;
    }

    @Override
    public <T> Optional<T> getAndDelete(CacheKey key, Class<T> type) {
        Optional<Entry> entry = live(key);
        entries.remove(key.value());
        return entry.map(value -> type.cast(value.value()));
    }

    @Override
    public boolean delete(CacheKey key) {
        return entries.remove(key.value()) != null;
    }

    @Override
    public boolean exists(CacheKey key) {
        return live(key).isPresent();
    }

    public Object value(CacheKey key) {
        return live(key).map(Entry::value).orElse(null);
    }

    public Duration ttl(CacheKey key) {
        return live(key)
                .map(entry -> Duration.between(clock.instant(), entry.expiresAt()))
                .orElse(null);
    }

    public Set<String> keys() {
        entries.keySet().removeIf(key -> live(new CacheKey(key)).isEmpty());
        return Set.copyOf(entries.keySet());
    }

    private Optional<Entry> live(CacheKey key) {
        Entry entry = entries.get(key.value());
        if (entry == null) {
            return Optional.empty();
        }
        if (!entry.expiresAt().isAfter(clock.instant())) {
            entries.remove(key.value(), entry);
            return Optional.empty();
        }
        return Optional.of(entry);
    }

    private static void requirePositiveTtl(Duration ttl) {
        if (ttl == null || ttl.isZero() || ttl.isNegative() || ttl.toMillis() < 1) {
            throw new IllegalArgumentException("ttl must be positive but was " + ttl);
        }
    }

    private record Entry(Object value, Instant expiresAt) {
    }
}