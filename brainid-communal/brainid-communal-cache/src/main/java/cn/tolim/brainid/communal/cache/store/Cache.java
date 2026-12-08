package cn.tolim.brainid.communal.cache.store;

import java.time.Duration;
import java.util.Optional;

import cn.tolim.brainid.communal.cache.key.CacheKey;

public interface Cache {

    <T> Optional<T> get(CacheKey key, Class<T> type);

    void put(CacheKey key, Object value, Duration ttl);

    boolean putIfAbsent(CacheKey key, Object value, Duration ttl);

    long increment(CacheKey key, long delta, Duration ttl);

    <T> Optional<T> getAndDelete(CacheKey key, Class<T> type);

    boolean delete(CacheKey key);

    boolean exists(CacheKey key);
}