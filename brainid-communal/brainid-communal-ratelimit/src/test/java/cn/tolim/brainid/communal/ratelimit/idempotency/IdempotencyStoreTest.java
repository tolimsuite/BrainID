package cn.tolim.brainid.communal.ratelimit.idempotency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Duration;

import cn.tolim.brainid.communal.cache.key.CacheKey;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.test.cache.InMemoryCache;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class IdempotencyStoreTest {

    private static final String KEY = "payment:user@example.com";
    private static final String OTHER_KEY = "refund:other@example.com";
    private static final Duration TTL = Duration.ofMinutes(5);

    private static CryptoFacade cryptoFacade;

    private final InMemoryCache cache = new InMemoryCache();
    private final IdempotencyStore store = new IdempotencyStore(cache, cryptoFacade.digests());

    @BeforeAll
    static void setUp() {
        cryptoFacade = CryptoFacade.create();
    }

    @AfterAll
    static void tearDown() {
        cryptoFacade.close();
    }

    @Test
    void firstClaimSucceedsAndSecondClaimFails() {
        assertThat(store.claim(KEY, TTL)).isTrue();
        assertThat(store.claim(KEY, TTL)).isFalse();
    }

    @Test
    void releaseAllowsTheKeyToBeClaimedAgain() {
        assertThat(store.claim(KEY, TTL)).isTrue();

        store.release(KEY);

        assertThat(store.claim(KEY, TTL)).isTrue();
    }

    @Test
    void tracksClaimsPerKey() {
        assertThat(store.claim(KEY, TTL)).isTrue();
        assertThat(store.claim(OTHER_KEY, TTL)).isTrue();
    }

    @Test
    void recordsTheTtlOnTheHashedClaimKey() {
        store.claim(KEY, TTL);
        CacheKey claim = CacheKey.versioned(1, "ratelimit", "idempotency_claim", cryptoFacade.digests().sha256Hex(KEY));

        assertThat(cache.recordedTtl(claim)).contains(TTL);
        assertThat(claim.value()).doesNotContain("user@example.com").doesNotContain("@");
    }

    @Test
    void releaseOfAnUnclaimedKeyIsANoOp() {
        store.release(KEY);

        assertThat(store.claim(KEY, TTL)).isTrue();
    }

    @Test
    void rejectsBlankKey() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> store.claim(null, TTL))
                .withMessage("key must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> store.claim("   ", TTL))
                .withMessage("key must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> store.release(""))
                .withMessage("key must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> store.release(null))
                .withMessage("key must not be blank");
    }

    @Test
    void rejectsNonPositiveTtl() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> store.claim(KEY, null))
                .withMessage("ttl must be positive but was null");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> store.claim(KEY, Duration.ZERO))
                .withMessage("ttl must be positive but was PT0S");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> store.claim(KEY, Duration.ofSeconds(-1)))
                .withMessage("ttl must be positive but was PT-1S");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> store.claim(KEY, Duration.ofNanos(999_999)))
                .withMessage("ttl must be positive but was PT0.000999999S");
    }
}