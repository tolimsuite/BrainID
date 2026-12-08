package cn.tolim.brainid.communal.ratelimit.replay;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import cn.tolim.brainid.communal.cache.key.CacheKey;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.test.cache.InMemoryCache;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ReplayGuardTest {

    private static final Instant NOW = Instant.parse("2026-01-02T03:04:05Z");
    private static final Duration WINDOW = Duration.ofMinutes(2);
    private static final String NONCE = "nonce-alice@example.com";

    private static CryptoFacade cryptoFacade;

    private final InMemoryCache cache = new InMemoryCache();
    private final ReplayGuard guard =
            new ReplayGuard(cache, cryptoFacade.digests(), Clock.fixed(NOW, ZoneOffset.UTC));

    @BeforeAll
    static void setUp() {
        cryptoFacade = CryptoFacade.create();
    }

    @AfterAll
    static void tearDown() {
        cryptoFacade.close();
    }

    @Test
    void acceptsAFreshNonceOnce() {
        assertThat(guard.accept(NONCE, NOW, WINDOW)).isTrue();
        assertThat(guard.accept(NONCE, NOW, WINDOW)).isFalse();
    }

    @Test
    void rejectsRepeatedNonceEvenWithADifferentTimestamp() {
        assertThat(guard.accept(NONCE, NOW.minusSeconds(30), WINDOW)).isTrue();
        assertThat(guard.accept(NONCE, NOW.plusSeconds(30), WINDOW)).isFalse();
    }

    @Test
    void acceptsTimestampsAtTheWindowBoundary() {
        assertThat(guard.accept("nonce-stale", NOW.minus(WINDOW), WINDOW)).isTrue();
        assertThat(guard.accept("nonce-future", NOW.plus(WINDOW), WINDOW)).isTrue();
    }

    @Test
    void rejectsStaleTimestampWithoutClaimingTheNonce() {
        assertThat(guard.accept(NONCE, NOW.minus(WINDOW).minusSeconds(1), WINDOW)).isFalse();
        assertThat(guard.accept(NONCE, NOW, WINDOW)).isTrue();
    }

    @Test
    void rejectsFutureTimestampBeyondTheWindow() {
        assertThat(guard.accept(NONCE, NOW.plus(WINDOW).plusSeconds(1), WINDOW)).isFalse();
        assertThat(guard.accept(NONCE, NOW, WINDOW)).isTrue();
    }

    @Test
    void recordsTheWindowOnTheHashedNonceKey() {
        guard.accept(NONCE, NOW, WINDOW);
        CacheKey nonceKey = CacheKey.versioned(1, "ratelimit", "replay_nonce", cryptoFacade.digests().sha256Hex(NONCE));

        assertThat(cache.recordedTtl(nonceKey)).contains(WINDOW);
        assertThat(nonceKey.value()).doesNotContain(NONCE).doesNotContain("@");
    }

    @Test
    void rejectsBlankNonce() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> guard.accept(null, NOW, WINDOW))
                .withMessage("nonce must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> guard.accept("", NOW, WINDOW))
                .withMessage("nonce must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> guard.accept("   ", NOW, WINDOW))
                .withMessage("nonce must not be blank");
    }

    @Test
    void rejectsNullTimestamp() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> guard.accept(NONCE, null, WINDOW))
                .withMessage("timestamp must not be null");
    }

    @Test
    void rejectsNonPositiveWindow() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> guard.accept(NONCE, NOW, null))
                .withMessage("window must be positive but was null");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> guard.accept(NONCE, NOW, Duration.ZERO))
                .withMessage("window must be positive but was PT0S");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> guard.accept(NONCE, NOW, Duration.ofSeconds(-1)))
                .withMessage("window must be positive but was PT-1S");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> guard.accept(NONCE, NOW, Duration.ofNanos(999_999)))
                .withMessage("window must be positive but was PT0.000999999S");
    }
}