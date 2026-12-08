package cn.tolim.brainid.communal.test.cache;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import cn.tolim.brainid.communal.cache.key.CacheKey;
import org.junit.jupiter.api.Test;

class InMemoryCacheTest {

    private static final Duration TTL = Duration.ofMinutes(5);

    private final InMemoryCache cache = new InMemoryCache();

    @Test
    void getReturnsPreviouslyPutValue() {
        CacheKey key = CacheKey.of("sso", "session", "put-get");

        cache.put(key, "value", TTL);

        assertThat(cache.get(key, String.class)).contains("value");
    }

    @Test
    void getReturnsEmptyForMissingKey() {
        assertThat(cache.get(CacheKey.of("sso", "session", "missing"), String.class)).isEmpty();
    }

    @Test
    void putIfAbsentStoresValueWhenKeyAbsent() {
        CacheKey key = CacheKey.of("sso", "lock", "absent");

        assertThat(cache.putIfAbsent(key, "first", TTL)).isTrue();

        assertThat(cache.get(key, String.class)).contains("first");
    }

    @Test
    void putIfAbsentKeepsExistingValueWhenKeyPresent() {
        CacheKey key = CacheKey.of("sso", "lock", "present");
        cache.put(key, "first", TTL);

        assertThat(cache.putIfAbsent(key, "second", TTL)).isFalse();

        assertThat(cache.get(key, String.class)).contains("first");
    }

    @Test
    void incrementAccumulatesCounterAndRecordsTtl() {
        CacheKey key = CacheKey.of("sso", "attempts", "count");

        assertThat(cache.increment(key, 1, TTL)).isEqualTo(1);
        assertThat(cache.increment(key, 2, TTL)).isEqualTo(3);

        assertThat(cache.get(key, Long.class)).contains(3L);
        assertThat(cache.recordedTtl(key)).contains(TTL);
    }

    @Test
    void getAndDeleteReturnsValueOnlyOnce() {
        CacheKey key = CacheKey.of("sso", "verification", "code");
        cache.put(key, "123456", TTL);

        assertThat(cache.getAndDelete(key, String.class)).contains("123456");
        assertThat(cache.getAndDelete(key, String.class)).isEmpty();
        assertThat(cache.exists(key)).isFalse();
    }

    @Test
    void deleteRemovesKeyAndExistsReportsPresence() {
        CacheKey key = CacheKey.of("sso", "token", "delete");
        cache.put(key, "value", TTL);

        assertThat(cache.exists(key)).isTrue();
        assertThat(cache.delete(key)).isTrue();
        assertThat(cache.exists(key)).isFalse();
        assertThat(cache.delete(key)).isFalse();
    }
}