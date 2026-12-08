package cn.tolim.brainid.communal.cache.store;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.communal.cache.error.CacheException;
import cn.tolim.brainid.communal.cache.key.CacheKey;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.data.redis.core.types.Expiration;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

public final class RedisCache implements Cache {

    private static final RedisScript<Long> INCREMENT_SCRIPT = new DefaultRedisScript<>(
            "local current = redis.call('INCRBY', KEYS[1], ARGV[1]) "
                    + "if redis.call('PTTL', KEYS[1]) < 0 then "
                    + "redis.call('PEXPIRE', KEYS[1], ARGV[2]) end "
                    + "return current",
            Long.class);

    private final StringRedisTemplate redisTemplate;
    private final JsonMapper jsonMapper;

    public RedisCache(StringRedisTemplate redisTemplate, JsonMapper jsonMapper) {
        this.redisTemplate = redisTemplate;
        this.jsonMapper = jsonMapper;
    }

    @Override
    public <T> Optional<T> get(CacheKey key, Class<T> type) {
        String json = redisTemplate.opsForValue().get(key.value());
        return decode(key, type, json);
    }

    @Override
    public void put(CacheKey key, Object value, Duration ttl) {
        requirePositiveTtl(ttl);
        requireValue(value);
        redisTemplate.opsForValue().set(key.value(), encode(key, value), Expiration.milliseconds(ttl.toMillis()));
    }

    @Override
    public boolean putIfAbsent(CacheKey key, Object value, Duration ttl) {
        requirePositiveTtl(ttl);
        requireValue(value);
        return redisTemplate.opsForValue()
                .setIfAbsent(key.value(), encode(key, value), Expiration.milliseconds(ttl.toMillis()));
    }

    @Override
    public long increment(CacheKey key, long delta, Duration ttl) {
        requirePositiveDelta(delta);
        requirePositiveTtl(ttl);
        return redisTemplate.execute(
                INCREMENT_SCRIPT, List.of(key.value()), Long.toString(delta), Long.toString(ttl.toMillis()));
    }

    @Override
    public <T> Optional<T> getAndDelete(CacheKey key, Class<T> type) {
        String json = redisTemplate.opsForValue().getAndDelete(key.value());
        return decode(key, type, json);
    }

    @Override
    public boolean delete(CacheKey key) {
        return redisTemplate.delete(key.value());
    }

    @Override
    public boolean exists(CacheKey key) {
        return redisTemplate.hasKey(key.value());
    }

    private String encode(CacheKey key, Object value) {
        try {
            return jsonMapper.writeValueAsString(value);
        } catch (JacksonException e) {
            throw new CacheException(
                    "cannot encode cache value for key " + key.value() + " of type " + value.getClass().getName(), e);
        }
    }

    private <T> Optional<T> decode(CacheKey key, Class<T> type, String json) {
        if (json == null) {
            return Optional.empty();
        }
        try {
            return Optional.ofNullable(jsonMapper.readValue(json, type));
        } catch (JacksonException e) {
            throw new CacheException("cannot decode cache value for key " + key.value() + " as " + type.getName(), e);
        }
    }

    private static void requirePositiveTtl(Duration ttl) {
        if (ttl == null) {
            throw new IllegalArgumentException("ttl must not be null");
        }
        if (ttl.isZero() || ttl.isNegative()) {
            throw new IllegalArgumentException("ttl must be positive but was " + ttl);
        }
        // Expiration truncates sub-millisecond durations to a zero expire time, which Redis rejects.
        if (ttl.toMillis() == 0) {
            throw new IllegalArgumentException("ttl " + ttl + " must be at least 1 millisecond");
        }
    }

    private static void requirePositiveDelta(long delta) {
        if (delta < 1) {
            throw new IllegalArgumentException("delta must be positive but was " + delta);
        }
    }

    private static void requireValue(Object value) {
        if (value == null) {
            throw new IllegalArgumentException("value must not be null");
        }
    }
}