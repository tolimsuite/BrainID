package cn.tolim.brainid.protocol.cas;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import cn.tolim.brainid.communal.cache.key.CacheKey;
import cn.tolim.brainid.communal.cache.store.Cache;

public final class InMemoryCache implements Cache {

    private final Map<CacheKey, Object> values = new HashMap<>();
    private final Map<CacheKey, Duration> recordedTtls = new HashMap<>();

    @Override
    public <T> Optional<T> get(CacheKey key, Class<T> type) {
        return Optional.ofNullable(type.cast(values.get(key)));
    }

    @Override
    public void put(CacheKey key, Object value, Duration ttl) {
        values.put(key, value);
        recordedTtls.put(key, ttl);
    }

    @Override
    public boolean putIfAbsent(CacheKey key, Object value, Duration ttl) {
        if (values.containsKey(key)) {
            return false;
        }
        put(key, value, ttl);
        return true;
    }

    @Override
    public long increment(CacheKey key, long delta, Duration ttl) {
        long updated = (Long) values.getOrDefault(key, 0L) + delta;
        values.put(key, updated);
        recordedTtls.put(key, ttl);
        return updated;
    }

    @Override
    public <T> Optional<T> getAndDelete(CacheKey key, Class<T> type) {
        recordedTtls.remove(key);
        return Optional.ofNullable(type.cast(values.remove(key)));
    }

    @Override
    public boolean delete(CacheKey key) {
        recordedTtls.remove(key);
        return values.remove(key) != null;
    }

    @Override
    public boolean exists(CacheKey key) {
        return values.containsKey(key);
    }

    public Set<CacheKey> keys() {
        return Set.copyOf(values.keySet());
    }

    public Optional<Duration> recordedTtl(CacheKey key) {
        return Optional.ofNullable(recordedTtls.get(key));
    }
}