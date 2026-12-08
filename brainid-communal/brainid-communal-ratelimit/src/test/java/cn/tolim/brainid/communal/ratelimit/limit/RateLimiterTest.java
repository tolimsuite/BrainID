package cn.tolim.brainid.communal.ratelimit.limit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Duration;

import cn.tolim.brainid.communal.cache.key.CacheKey;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.test.cache.InMemoryCache;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class RateLimiterTest {

    private static final String KEY = "login:user@example.com";
    private static final String OTHER_KEY = "login:other@example.com";
    private static final RateLimitPolicy POLICY = new RateLimitPolicy(3, Duration.ofMinutes(1));

    private static CryptoFacade cryptoFacade;

    private final InMemoryCache cache = new InMemoryCache();
    private final RateLimiter limiter = new RateLimiter(cache, cryptoFacade.digests());

    @BeforeAll
    static void setUp() {
        cryptoFacade = CryptoFacade.create();
    }

    @AfterAll
    static void tearDown() {
        cryptoFacade.close();
    }

    @Test
    void allowsRequestsUpToTheLimitAndRejectsTheRest() {
        assertThat(limiter.tryAcquire(KEY, POLICY)).isTrue();
        assertThat(limiter.tryAcquire(KEY, POLICY)).isTrue();
        assertThat(limiter.tryAcquire(KEY, POLICY)).isTrue();
        assertThat(limiter.tryAcquire(KEY, POLICY)).isFalse();
        assertThat(limiter.tryAcquire(KEY, POLICY)).isFalse();
    }

    @Test
    void countsEachKeyInItsOwnBucket() {
        limiter.tryAcquire(KEY, POLICY);
        limiter.tryAcquire(KEY, POLICY);
        limiter.tryAcquire(KEY, POLICY);
        limiter.tryAcquire(KEY, POLICY);

        assertThat(limiter.tryAcquire(KEY, POLICY)).isFalse();
        assertThat(limiter.tryAcquire(OTHER_KEY, POLICY)).isTrue();
    }

    @Test
    void recordsThePolicyWindowOnTheHashedBucketKey() {
        limiter.tryAcquire(KEY, POLICY);
        CacheKey bucket = CacheKey.versioned(1, "ratelimit", "bucket", cryptoFacade.digests().sha256Hex(KEY));

        assertThat(cache.recordedTtl(bucket)).contains(POLICY.window());
        assertThat(bucket.value()).doesNotContain("user@example.com").doesNotContain("@");
    }

    @Test
    void rejectsBlankKey() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> limiter.tryAcquire(null, POLICY))
                .withMessage("key must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> limiter.tryAcquire("", POLICY))
                .withMessage("key must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> limiter.tryAcquire("   ", POLICY))
                .withMessage("key must not be blank");
    }

    @Test
    void rejectsUndefinedPolicy() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> limiter.tryAcquire(KEY, null))
                .withMessage("policy must not be null");
    }
}