package cn.tolim.brainid.core.authn;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import cn.tolim.brainid.communal.cache.store.Cache;
import cn.tolim.brainid.communal.cache.key.CacheKey;

public final class InMemoryCache implements Cache {

    private final Map<String, Object> values = new ConcurrentHashMap<>();
    private final Map<String, Duration> ttls = new ConcurrentHashMap<>();

    @Override
    public <T> Optional<T> get(CacheKey key, Class<T> type) {
        return Optional.ofNullable(values.get(key.value())).map(type::cast);
    }

    @Override
    public void put(CacheKey key, Object value, Duration ttl) {
        values.put(key.value(), value);
        ttls.put(key.value(), ttl);
    }

    @Override
    public boolean putIfAbsent(CacheKey key, Object value, Duration ttl) {
        if (values.containsKey(key.value())) {
            return false;
        }
        put(key, value, ttl);
        return true;
    }

    @Override
    public synchronized long increment(CacheKey key, long delta, Duration ttl) {
        long current = (Long) values.getOrDefault(key.value(), 0L) + delta;
        values.put(key.value(), current);
        ttls.putIfAbsent(key.value(), ttl);
        return current;
    }

    @Override
    public <T> Optional<T> getAndDelete(CacheKey key, Class<T> type) {
        ttls.remove(key.value());
        return Optional.ofNullable(values.remove(key.value())).map(type::cast);
    }

    @Override
    public boolean delete(CacheKey key) {
        ttls.remove(key.value());
        return values.remove(key.value()) != null;
    }

    @Override
    public boolean exists(CacheKey key) {
        return values.containsKey(key.value());
    }

    public Object value(CacheKey key) {
        return values.get(key.value());
    }

    public Duration ttl(CacheKey key) {
        return ttls.get(key.value());
    }
}