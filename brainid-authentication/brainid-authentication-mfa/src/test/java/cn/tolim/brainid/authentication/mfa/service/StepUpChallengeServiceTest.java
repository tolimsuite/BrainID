package cn.tolim.brainid.authentication.mfa.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNoException;

import java.time.Duration;

import cn.tolim.brainid.core.authn.mfa.OneTimeCodes;
import cn.tolim.brainid.core.authn.mfa.VerificationCodePolicy;
import cn.tolim.brainid.communal.cache.key.CacheKey;
import cn.tolim.brainid.communal.core.error.UnauthorizedException;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.authentication.mfa.domain.MfaFactor;
import cn.tolim.brainid.authentication.mfa.error.MfaErrorCodes;
import cn.tolim.brainid.authentication.mfa.error.MfaVerificationException;
import cn.tolim.brainid.communal.test.cache.InMemoryCache;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class StepUpChallengeServiceTest {

    private static final long ACCOUNT_ID = 42L;
    private static final long OTHER_ACCOUNT_ID = 43L;
    private static final Duration TTL = Duration.ofMinutes(10);
    private static final VerificationCodePolicy POLICY = new VerificationCodePolicy(6, TTL);
    private static final String SUBJECT_PREFIX = "mfa:step-up:";

    private static CryptoFacade cryptoFacade;

    private final InMemoryCache cache = new InMemoryCache();
    private final OneTimeCodes oneTimeCodes = new OneTimeCodes(cache, cryptoFacade, POLICY);
    private final StepUpChallengeService stepUp = new StepUpChallengeService(oneTimeCodes);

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
        String code = stepUp.issue(ACCOUNT_ID);

        assertThat(code).hasSize(6).containsOnlyDigits();
        assertThat(stepUp.verify(ACCOUNT_ID, code)).isTrue();
        assertThat(stepUp.verify(ACCOUNT_ID, code)).isFalse();
    }

    @Test
    void rejectsWrongCodeAndBurnsTheChallenge() {
        String code = stepUp.issue(ACCOUNT_ID);

        assertThat(stepUp.verify(ACCOUNT_ID, wrongCode(code))).isFalse();
        assertThat(stepUp.verify(ACCOUNT_ID, code)).isFalse();
    }

    @Test
    void bindsTheChallengeToTheAccount() {
        String code = stepUp.issue(ACCOUNT_ID);

        assertThat(stepUp.verify(OTHER_ACCOUNT_ID, code)).isFalse();
        assertThat(stepUp.verify(ACCOUNT_ID, code)).isTrue();
    }

    @Test
    void recordsThePolicyTtlOnTheChallengeEntry() {
        String code = stepUp.issue(ACCOUNT_ID);

        CacheKey key = challengeKey(ACCOUNT_ID);
        assertThat(cache.recordedTtl(key)).contains(TTL);
        assertThat(cache.get(key, String.class))
                .hasValueSatisfying(stored -> assertThat(stored).isNotEqualTo(code).doesNotContain(code));
    }

    @Test
    void rejectsTheChallengeOnceItsCacheEntryExpires() {
        String code = stepUp.issue(ACCOUNT_ID);
        assertThat(cache.delete(challengeKey(ACCOUNT_ID))).isTrue();

        assertThat(stepUp.verify(ACCOUNT_ID, code)).isFalse();
    }

    @Test
    void rejectsMalformedCodesWithoutConsumingTheChallenge() {
        String code = stepUp.issue(ACCOUNT_ID);

        assertThat(stepUp.verify(ACCOUNT_ID, null)).isFalse();
        assertThat(stepUp.verify(ACCOUNT_ID, "abc123")).isFalse();
        assertThat(stepUp.verify(ACCOUNT_ID, "12345")).isFalse();
        assertThat(stepUp.verify(ACCOUNT_ID, "1234567")).isFalse();
        assertThat(stepUp.verify(ACCOUNT_ID, code)).isTrue();
    }

    @Test
    void requireVerifiedThrowsUnauthorizedWithoutLeakingTheCode() {
        String code = stepUp.issue(ACCOUNT_ID);
        String wrong = wrongCode(code);

        assertThatExceptionOfType(MfaVerificationException.class)
                .isThrownBy(() -> stepUp.requireVerified(ACCOUNT_ID, MfaFactor.EMAIL_CODE, wrong))
                .isInstanceOf(UnauthorizedException.class)
                .satisfies(exception -> {
                    assertThat(exception.getCode()).isEqualTo(MfaErrorCodes.MFA_CODE_INVALID);
                    assertThat(exception.factor()).isEqualTo(MfaFactor.EMAIL_CODE);
                    assertThat(exception.getMessage()).doesNotContain(wrong, code);
                });
    }

    @Test
    void requireVerifiedAcceptsAValidCode() {
        String code = stepUp.issue(ACCOUNT_ID);

        assertThatNoException()
                .isThrownBy(() -> stepUp.requireVerified(ACCOUNT_ID, MfaFactor.SMS_CODE, code));
        assertThat(stepUp.verify(ACCOUNT_ID, code)).isFalse();
    }

    @Test
    void rejectsNonPositiveAccountIds() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> stepUp.issue(0))
                .withMessage("accountId must be positive but was 0");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> stepUp.verify(-1, "123456"))
                .withMessage("accountId must be positive but was -1");
    }

    // mirrors the cache key layout of OneTimeCodes so the fixture can report the recorded TTL
    private static CacheKey challengeKey(long accountId) {
        return CacheKey.versioned(
                1, "authn", "verification_code", cryptoFacade.digests().sha256Hex(SUBJECT_PREFIX + accountId));
    }

    private static String wrongCode(String code) {
        char last = code.charAt(code.length() - 1);
        return code.substring(0, code.length() - 1) + (last == '0' ? '1' : '0');
    }
}