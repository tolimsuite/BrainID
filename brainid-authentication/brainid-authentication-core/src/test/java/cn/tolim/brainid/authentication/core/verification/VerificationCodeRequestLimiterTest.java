package cn.tolim.brainid.authentication.core.verification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.time.Duration;
import java.time.Instant;

import cn.tolim.brainid.authentication.core.MutableClock;
import cn.tolim.brainid.authentication.core.domain.CodeChannel;
import cn.tolim.brainid.authentication.core.error.AuthenticationErrorCodes;
import cn.tolim.brainid.authentication.core.error.VerificationCodeThrottledException;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.test.cache.InMemoryCache;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class VerificationCodeRequestLimiterTest {

    private static final String SUBJECT = "user@example.com";
    private static final Duration COOLDOWN = Duration.ofSeconds(60);
    private static final Duration WINDOW = Duration.ofHours(1);

    private static CryptoFacade cryptoFacade;

    private final MutableClock clock = MutableClock.at(Instant.parse("2026-02-03T04:05:06Z"));
    private final InMemoryCache cache = new InMemoryCache(clock);

    @BeforeAll
    static void setUp() {
        cryptoFacade = CryptoFacade.create();
    }

    @AfterAll
    static void tearDown() {
        cryptoFacade.close();
    }

    @Test
    void throttlesResendWithinTheCooldown() {
        VerificationCodeRequestLimiter limiter = limiter(10, COOLDOWN, WINDOW);

        limiter.acquire(CodeChannel.EMAIL, SUBJECT);

        assertThrottled(() -> limiter.acquire(CodeChannel.EMAIL, SUBJECT));
    }

    @Test
    void allowsResendOnceTheCooldownElapsed() {
        VerificationCodeRequestLimiter limiter = limiter(10, COOLDOWN, WINDOW);
        limiter.acquire(CodeChannel.EMAIL, SUBJECT);
        clock.advance(COOLDOWN);

        limiter.acquire(CodeChannel.EMAIL, SUBJECT);
    }

    @Test
    void throttlesAfterTheRequestBudgetIsSpent() {
        VerificationCodeRequestLimiter limiter = limiter(2, Duration.ofSeconds(1), WINDOW);
        limiter.acquire(CodeChannel.EMAIL, SUBJECT);
        clock.advance(Duration.ofSeconds(1));
        limiter.acquire(CodeChannel.EMAIL, SUBJECT);
        clock.advance(Duration.ofSeconds(1));

        assertThrottled(() -> limiter.acquire(CodeChannel.EMAIL, SUBJECT));
    }

    @Test
    void tracksChannelsIndependently() {
        VerificationCodeRequestLimiter limiter = limiter(10, COOLDOWN, WINDOW);

        limiter.acquire(CodeChannel.EMAIL, SUBJECT);
        limiter.acquire(CodeChannel.SMS, SUBJECT);
    }

    @Test
    void storesOnlyHashedSubjectsUnderVersionedKeys() {
        VerificationCodeRequestLimiter limiter = limiter(10, COOLDOWN, WINDOW);

        limiter.acquire(CodeChannel.EMAIL, SUBJECT);

        assertThat(cache.keyValues())
                .anyMatch(key -> key.startsWith("brainid:authentication:code_cooldown:v1:email:"))
                .anyMatch(key -> key.startsWith("brainid:ratelimit:bucket:v1:"))
                .allMatch(key -> key.startsWith("brainid:"))
                .allSatisfy(key -> assertThat(key).doesNotContain(SUBJECT));
    }

    private VerificationCodeRequestLimiter limiter(int maxRequests, Duration cooldown, Duration window) {
        return new VerificationCodeRequestLimiter(
                cache,
                cryptoFacade,
                new VerificationCodeProperties(3, cooldown, maxRequests, window));
    }

    private static void assertThrottled(ThrowingCallable callable) {
        assertThatExceptionOfType(VerificationCodeThrottledException.class)
                .isThrownBy(callable)
                .satisfies(exception -> {
                    assertThat(exception.getCode()).isEqualTo(AuthenticationErrorCodes.VERIFICATION_CODE_THROTTLED);
                    assertThat(exception.getMessage()).isEqualTo("verification code request is throttled");
                });
    }
}