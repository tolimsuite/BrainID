package cn.tolim.brainid.core.authn.mfa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Duration;

import cn.tolim.brainid.communal.cache.key.CacheKey;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.test.cache.InMemoryCache;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class OneTimeCodesTest {

    private static final String SUBJECT = "user@example.com";
    private static final VerificationCodePolicy POLICY = new VerificationCodePolicy(6, Duration.ofMinutes(10));

    private static CryptoFacade cryptoFacade;

    private final InMemoryCache cache = new InMemoryCache();
    private final OneTimeCodes codes = new OneTimeCodes(cache, cryptoFacade, POLICY);

    @BeforeAll
    static void setUp() {
        cryptoFacade = CryptoFacade.create();
    }

    @AfterAll
    static void tearDown() {
        cryptoFacade.close();
    }

    @Test
    void issuesSixDigitCodeAndVerifiesItOnce() {
        String code = codes.issue(SUBJECT);

        assertThat(code).hasSize(6).containsOnlyDigits();
        assertThat(codes.verify(SUBJECT, code)).isTrue();
        assertThat(codes.verify(SUBJECT, code)).isFalse();
    }

    @Test
    void consumesCodeOnWrongAttempt() {
        String code = codes.issue(SUBJECT);
        String wrong = code.equals("000000") ? "000001" : "000000";

        assertThat(codes.verify(SUBJECT, wrong)).isFalse();
        assertThat(codes.verify(SUBJECT, code)).isFalse();
    }

    @Test
    void storesOnlyADigestUnderHashedSubjectKey() {
        String code = codes.issue("  User@Example.COM  ");
        CacheKey key = key("user@example.com");

        assertThat(cache.value(key)).isInstanceOf(String.class);
        String stored = (String) cache.value(key);
        assertThat(stored).isNotEqualTo(code).doesNotContain(code);
        assertThat(key.value()).doesNotContain("user@example.com");
        assertThat(cache.ttl(key)).isEqualTo(POLICY.ttl());
    }

    @Test
    void normalizesSubjectBeforeIssuingAndVerifying() {
        String code = codes.issue("  User@Example.COM  ");

        assertThat(codes.verify("user@example.com", code)).isTrue();
    }

    @Test
    void rejectsMalformedCodesWithoutConsumingTheStoredCode() {
        String code = codes.issue(SUBJECT);

        assertThat(codes.verify(SUBJECT, null)).isFalse();
        assertThat(codes.verify(SUBJECT, "12345")).isFalse();
        assertThat(codes.verify(SUBJECT, "1234567")).isFalse();
        assertThat(codes.verify(SUBJECT, "12a456")).isFalse();
        assertThat(codes.verify(SUBJECT, code)).isTrue();
    }

    @Test
    void supportsOtherCodeLengths() {
        OneTimeCodes fourDigitCodes = new OneTimeCodes(
                cache, cryptoFacade, new VerificationCodePolicy(4, Duration.ofMinutes(5)));
        String code = fourDigitCodes.issue(SUBJECT);

        assertThat(code).hasSize(4).containsOnlyDigits();
        assertThat(fourDigitCodes.verify(SUBJECT, code)).isTrue();
    }

    @Test
    void rejectsBlankSubject() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> codes.issue(" "))
                .withMessage("subject must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> codes.verify(null, "123456"))
                .withMessage("subject must not be blank");
    }

    @Test
    void rejectsInvalidPolicy() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new VerificationCodePolicy(3, Duration.ofMinutes(5)))
                .withMessage("digits must be between 4 and 10: 3");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new VerificationCodePolicy(11, Duration.ofMinutes(5)))
                .withMessage("digits must be between 4 and 10: 11");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new VerificationCodePolicy(6, Duration.ZERO))
                .withMessageContaining("ttl must be positive");
    }

    private static CacheKey key(String normalizedSubject) {
        return CacheKey.versioned(
                1, "authn", "verification_code", cryptoFacade.digests().sha256Hex(normalizedSubject));
    }
}