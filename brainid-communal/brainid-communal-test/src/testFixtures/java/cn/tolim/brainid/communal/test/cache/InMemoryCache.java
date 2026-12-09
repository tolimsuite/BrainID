package cn.tolim.brainid.communal.test.cache;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

import cn.tolim.brainid.communal.cache.key.CacheKey;
import cn.tolim.brainid.communal.cache.store.Cache;

public final class InMemoryCache implements Cache {

    private final Clock clock;
    private final Map<CacheKey, Entry> entries = new ConcurrentHashMap<>();

    public InMemoryCache() {
        this(null);
    }

    public InMemoryCache(Clock clock) {
        this.clock = clock;
    }

    @Override
    public <T> Optional<T> get(CacheKey key, Class<T> type) {
        return live(key).map(entry -> type.cast(entry.value()));
    }

    @Override
    public void put(CacheKey key, Object value, Duration ttl) {
        entries.put(key, new Entry(value, ttl, expiryAfter(ttl)));
    }

    @Override
    public synchronized boolean putIfAbsent(CacheKey key, Object value, Duration ttl) {
        if (live(key).isPresent()) {
            return false;
        }
        entries.put(key, new Entry(value, ttl, expiryAfter(ttl)));
        return true;
    }

    @Override
    public synchronized long increment(CacheKey key, long delta, Duration ttl) {
        Optional<Entry> existing = live(key);
        long updated = (existing.isPresent() ? (Long) existing.get().value() : 0L) + delta;
        Instant expiresAt = existing.map(Entry::expiresAt).orElseGet(() -> expiryAfter(ttl));
        entries.put(key, new Entry(updated, ttl, expiresAt));
        return updated;
    }

    @Override
    public <T> Optional<T> getAndDelete(CacheKey key, Class<T> type) {
        Optional<Entry> entry = live(key);
        entries.remove(key);
        return entry.map(value -> type.cast(value.value()));
    }

    @Override
    public boolean delete(CacheKey key) {
        return entries.remove(key) != null;
    }

    @Override
    public boolean exists(CacheKey key) {
        return live(key).isPresent();
    }

    public Optional<Duration> recordedTtl(CacheKey key) {
        return Optional.ofNullable(entries.get(key)).map(Entry::ttl);
    }

    public Object value(CacheKey key) {
        return live(key).map(Entry::value).orElse(null);
    }

    public Duration ttl(CacheKey key) {
        return live(key)
                .map(entry -> clock == null
                        ? entry.ttl()
                        : Duration.between(clock.instant(), entry.expiresAt()))
                .orElse(null);
    }

    public Set<CacheKey> keys() {
        purgeExpired();
        return Set.copyOf(entries.keySet());
    }

    public Set<String> keyValues() {
        return keys().stream().map(CacheKey::value).collect(Collectors.toUnmodifiableSet());
    }

    private Optional<Entry> live(CacheKey key) {
        Entry entry = entries.get(key);
        if (entry == null) {
            return Optional.empty();
        }
        if (clock != null && !entry.expiresAt().isAfter(clock.instant())) {
            entries.remove(key, entry);
            return Optional.empty();
        }
        return Optional.of(entry);
    }

    private void purgeExpired() {
        if (clock == null) {
            return;
        }
        entries.keySet().removeIf(key -> live(key).isEmpty());
    }

    private Instant expiryAfter(Duration ttl) {
        return clock == null ? null : clock.instant().plus(ttl);
    }

    private record Entry(Object value, Duration ttl, Instant expiresAt) {
    }
}