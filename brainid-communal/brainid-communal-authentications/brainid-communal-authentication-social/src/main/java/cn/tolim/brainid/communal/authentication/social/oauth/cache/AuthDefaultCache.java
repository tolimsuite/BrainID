package cn.tolim.brainid.communal.authentication.social.oauth.cache;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

import java.time.Duration;

public class AuthDefaultCache implements AuthCache {

    private static final long TIMEOUT_MINUTES = 5;
    private static final long MAXIMUM_SIZE = 10_000;

    private final Cache<String, String> stateCache;

    public AuthDefaultCache() {
        this.stateCache = Caffeine.newBuilder()
                .maximumSize(MAXIMUM_SIZE)
                .expireAfterWrite(Duration.ofMinutes(TIMEOUT_MINUTES))
                .build();
    }

    @Override
    public void set(String key, String value) {
        stateCache.put(key, value);
    }

    @Override
    public String get(String key) {
        return stateCache.getIfPresent(key);
    }

    @Override
    public boolean containsKey(String key) {
        String value = stateCache.getIfPresent(key);
        return value != null && !value.isBlank();
    }

    @Override
    public void expire(String key) {
        stateCache.invalidate(key);
    }
}
