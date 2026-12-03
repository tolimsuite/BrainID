package cn.tolim.brainid.communal.authentication.social.oauth.cache;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AuthStateCacheTest {

    @Test
    void defaultCacheStoresReadsAndExpiresValues() {
        AuthDefaultCache cache = new AuthDefaultCache();

        cache.set("state-1", "value-1");

        assertThat(cache.get("state-1")).isEqualTo("value-1");
        assertThat(cache.containsKey("state-1")).isTrue();

        cache.expire("state-1");

        assertThat(cache.get("state-1")).isNull();
        assertThat(cache.containsKey("state-1")).isFalse();
    }

    @Test
    void defaultStateCacheSharesValuesAcrossCalls() {
        AuthDefaultStateCache.INSTANCE.cache("state-cache-key", "state-cache-value");
        try {
            assertThat(AuthDefaultStateCache.INSTANCE.get("state-cache-key"))
                    .isEqualTo("state-cache-value");
            assertThat(AuthDefaultStateCache.INSTANCE.containsKey("state-cache-key")).isTrue();
        } finally {
            AuthDefaultStateCache.INSTANCE.expire("state-cache-key");
        }
        assertThat(AuthDefaultStateCache.INSTANCE.containsKey("state-cache-key")).isFalse();
    }

    @Test
    void blankCachedValueIsNotConsideredPresent() {
        AuthDefaultCache cache = new AuthDefaultCache();

        cache.set("blank", " ");

        assertThat(cache.containsKey("blank")).isFalse();
    }
}
