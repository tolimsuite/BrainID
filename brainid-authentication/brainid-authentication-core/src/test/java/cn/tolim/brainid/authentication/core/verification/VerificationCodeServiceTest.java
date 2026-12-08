package cn.tolim.brainid.authentication.core.verification;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import cn.tolim.brainid.authentication.core.InMemoryCache;
import cn.tolim.brainid.authentication.core.MutableClock;
import cn.tolim.brainid.authentication.core.domain.CodeChannel;
import cn.tolim.brainid.communal.cache.key.CacheKey;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.core.authn.mfa.VerificationCodePolicy;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class VerificationCodeServiceTest {

    private static final String SUBJECT = "user@example.com";
    private static final VerificationCodePolicy POLICY = new VerificationCodePolicy(6, Duration.ofMinutes(10));
    private static final int MAX_ATTEMPTS = 3;
    private static final VerificationCodeProperties PROPERTIES = new VerificationCodeProperties(
            MAX_ATTEMPTS, Duration.ofSeconds(60), 10, Duration.ofHours(1));

    private static CryptoFacade cryptoFacade;

    private final MutableClock clock = MutableClock.at(Instant.parse("2026-02-03T04:05:06Z"));
    private final InMemoryCache cache = new InMemoryCache(clock);
    private final VerificationCodeService codes =
            new VerificationCodeService(cache, cryptoFacade, clock, POLICY, PROPERTIES);

    @BeforeAll
    static void setUp() {
        cryptoFacade = CryptoFacade.create();
    }

    @AfterAll
    static void tearDown() {
        cryptoFacade.close();
    }

    @Test
    void storesOnlyADigestUnderAVersionedChannelKey() {
        String code = codes.issue(CodeChannel.EMAIL, SUBJECT);
        CacheKey key = CacheKey.versioned(
                1, "authentication", "login_code", "email", cryptoFacade.digests().sha256Hex(SUBJECT));

        assertThat(code).hasSize(6).containsOnlyDigits();
        assertThat(cache.value(key)).isInstanceOf(VerificationCodeEntry.class);
        VerificationCodeEntry entry = (VerificationCodeEntry) cache.value(key);
        assertThat(entry.digest()).isNotEqualTo(code).doesNotContain(code);
        assertThat(entry.failedAttempts()).isZero();
        assertThat(cache.ttl(key)).isEqualTo(POLICY.ttl());
        assertThat(key.value()).startsWith("brainid:authentication:login_code:v1:email:")
                .doesNotContain(SUBJECT);
    }

    @Test
    void verifiesAndConsumesTheCodeOnce() {
        String code = codes.issue(CodeChannel.EMAIL, SUBJECT);

        assertThat(codes.verify(CodeChannel.EMAIL, SUBJECT, code)).isEqualTo(VerificationCodeOutcome.VERIFIED);
        assertThat(codes.verify(CodeChannel.EMAIL, SUBJECT, code)).isEqualTo(VerificationCodeOutcome.ABSENT);
    }

    @Test
    void countsFailedAttemptsAndKeepsTheCodeUntilTheyAreExhausted() {
        String code = codes.issue(CodeChannel.EMAIL, SUBJECT);
        String wrong = wrongCode(code);

        assertThat(codes.verify(CodeChannel.EMAIL, SUBJECT, wrong)).isEqualTo(VerificationCodeOutcome.MISMATCH);
        assertThat(codes.verify(CodeChannel.EMAIL, SUBJECT, wrong)).isEqualTo(VerificationCodeOutcome.MISMATCH);
        assertThat(codes.verify(CodeChannel.EMAIL, SUBJECT, wrong))
                .isEqualTo(VerificationCodeOutcome.ATTEMPTS_EXHAUSTED);
        assertThat(codes.verify(CodeChannel.EMAIL, SUBJECT, code)).isEqualTo(VerificationCodeOutcome.ABSENT);
    }

    @Test
    void keepsTheOriginalExpiryAcrossFailedAttempts() {
        String code = codes.issue(CodeChannel.EMAIL, SUBJECT);
        clock.advance(Duration.ofMinutes(1));

        assertThat(codes.verify(CodeChannel.EMAIL, SUBJECT, wrongCode(code)))
                .isEqualTo(VerificationCodeOutcome.MISMATCH);

        clock.advance(Duration.ofMinutes(9).minusSeconds(1));
        assertThat(codes.verify(CodeChannel.EMAIL, SUBJECT, code)).isEqualTo(VerificationCodeOutcome.VERIFIED);
    }

    @Test
    void expiresTheCodeAfterItsTimeToLive() {
        String code = codes.issue(CodeChannel.EMAIL, SUBJECT);

        clock.advance(POLICY.ttl());

        assertThat(codes.verify(CodeChannel.EMAIL, SUBJECT, code)).isEqualTo(VerificationCodeOutcome.ABSENT);
    }

    @Test
    void treatsAStoredCodeWithPassedExpiryAsExpired() {
        String subject = "expired@example.com";
        CacheKey key = CacheKey.versioned(
                1, "authentication", "login_code", "email", cryptoFacade.digests().sha256Hex(subject));
        cache.put(
                key,
                new VerificationCodeEntry(
                        cryptoFacade.digests().sha256Hex(subject + ":123456"), clock.instant(), 0),
                Duration.ofMinutes(1));

        assertThat(codes.verify(CodeChannel.EMAIL, subject, "123456"))
                .isEqualTo(VerificationCodeOutcome.EXPIRED);
    }

    @Test
    void countsMalformedCodesAsFailedAttempts() {
        String code = codes.issue(CodeChannel.EMAIL, SUBJECT);

        assertThat(codes.verify(CodeChannel.EMAIL, SUBJECT, null)).isEqualTo(VerificationCodeOutcome.MISMATCH);
        assertThat(codes.verify(CodeChannel.EMAIL, SUBJECT, "12345")).isEqualTo(VerificationCodeOutcome.MISMATCH);
        assertThat(codes.verify(CodeChannel.EMAIL, SUBJECT, "12a456"))
                .isEqualTo(VerificationCodeOutcome.ATTEMPTS_EXHAUSTED);
        assertThat(codes.verify(CodeChannel.EMAIL, SUBJECT, code)).isEqualTo(VerificationCodeOutcome.ABSENT);
    }

    @Test
    void keepsChannelsIndependent() {
        String code = codes.issue(CodeChannel.EMAIL, SUBJECT);

        assertThat(codes.verify(CodeChannel.SMS, SUBJECT, code)).isEqualTo(VerificationCodeOutcome.ABSENT);
        assertThat(codes.verify(CodeChannel.EMAIL, SUBJECT, code)).isEqualTo(VerificationCodeOutcome.VERIFIED);
    }

    @Test
    void reportsAbsentWhenNothingWasIssued() {
        assertThat(codes.verify(CodeChannel.EMAIL, "ghost@example.com", "123456"))
                .isEqualTo(VerificationCodeOutcome.ABSENT);
    }

    @Test
    void replacesThePreviousCodeOnReissue() {
        String first = codes.issue(CodeChannel.EMAIL, SUBJECT);
        String second = first;
        while (second.equals(first)) {
            second = codes.issue(CodeChannel.EMAIL, SUBJECT);
        }

        assertThat(codes.verify(CodeChannel.EMAIL, SUBJECT, first)).isEqualTo(VerificationCodeOutcome.MISMATCH);
        assertThat(codes.verify(CodeChannel.EMAIL, SUBJECT, second)).isEqualTo(VerificationCodeOutcome.VERIFIED);
    }

    private static String wrongCode(String code) {
        return code.equals("000000") ? "000001" : "000000";
    }
}