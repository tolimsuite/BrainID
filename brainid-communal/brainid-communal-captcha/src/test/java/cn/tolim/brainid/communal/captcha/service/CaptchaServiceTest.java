package cn.tolim.brainid.communal.captcha.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import cn.tolim.brainid.communal.cache.key.CacheKey;
import cn.tolim.brainid.communal.captcha.config.CaptchaProperties;
import cn.tolim.brainid.communal.captcha.domain.CaptchaChallenge;
import cn.tolim.brainid.communal.captcha.domain.CaptchaType;
import cn.tolim.brainid.communal.captcha.error.CaptchaTypeDisabledException;
import cn.tolim.brainid.communal.captcha.image.CaptchaImageRenderer;
import cn.tolim.brainid.communal.captcha.store.StoredAnswer;
import cn.tolim.brainid.communal.captcha.store.StoredTarget;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.test.cache.InMemoryCache;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CaptchaServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-02T03:04:05Z");
    private static final Duration TTL = Duration.ofMinutes(2);
    private static final int WIDTH = 320;
    private static final int HEIGHT = 160;
    private static final CaptchaProperties PROPERTIES = properties(true, true);
    private static final Pattern QUESTION = Pattern.compile("(\\d+) ([+-]) (\\d+) = \\?");
    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};

    private static CryptoFacade cryptoFacade;

    private final InMemoryCache cache = new InMemoryCache();
    private CaptchaService service;

    @BeforeAll
    static void createCryptoFacade() {
        cryptoFacade = CryptoFacade.create();
    }

    @AfterAll
    static void closeCryptoFacade() {
        cryptoFacade.close();
    }

    @BeforeEach
    void createService() {
        service = service(Clock.fixed(NOW, ZoneOffset.UTC), PROPERTIES);
    }

    @Test
    void createsArithmeticChallengeWithoutImages() {
        CaptchaChallenge challenge = service.create(CaptchaType.ARITHMETIC);

        assertThat(challenge.id()).isNotBlank().hasSize(32);
        assertThat(challenge.type()).isEqualTo(CaptchaType.ARITHMETIC);
        assertThat(challenge.question()).matches(QUESTION.pattern());
        assertThat(challenge.backgroundImageBase64()).isNull();
        assertThat(challenge.puzzleImageBase64()).isNull();
    }

    @Test
    void verifiesArithmeticAnswerOnce() {
        CaptchaChallenge challenge = service.create(CaptchaType.ARITHMETIC);
        String answer = arithmeticAnswer(challenge.question());

        assertThat(service.verify(challenge.id(), answer)).isTrue();
        assertThat(service.verify(challenge.id(), answer)).isFalse();
    }

    @Test
    void rejectsWrongArithmeticAnswerAndConsumesChallenge() {
        CaptchaChallenge challenge = service.create(CaptchaType.ARITHMETIC);
        String answer = arithmeticAnswer(challenge.question());
        String wrong = Integer.toString(Integer.parseInt(answer) + 1);

        assertThat(service.verify(challenge.id(), wrong)).isFalse();
        assertThat(service.verify(challenge.id(), answer)).isFalse();
    }

    @Test
    void rejectsUnknownArithmeticChallenge() {
        assertThat(service.verify("0".repeat(32), "7")).isFalse();
    }

    @Test
    void storesOnlyHashedAnswerUnderHashedChallengeId() {
        CaptchaChallenge challenge = service.create(CaptchaType.ARITHMETIC);
        String answer = arithmeticAnswer(challenge.question());
        CacheKey key = arithmeticKey(challenge.id());

        StoredAnswer stored = cache.get(key, StoredAnswer.class).orElseThrow();

        assertThat(stored.digest())
                .hasSize(64)
                .isEqualTo(cryptoFacade.digests().sha256Hex(answer))
                .isNotEqualTo(answer);
        assertThat(stored.expiresAt()).isEqualTo(NOW.plus(TTL));
        assertThat(key.value()).doesNotContain(challenge.id());
        assertThat(cache.recordedTtl(key)).contains(TTL);
    }

    @Test
    void rejectsBlankArithmeticInput() {
        CaptchaChallenge challenge = service.create(CaptchaType.ARITHMETIC);
        String answer = arithmeticAnswer(challenge.question());

        assertThat(service.verify(null, answer)).isFalse();
        assertThat(service.verify(" ", answer)).isFalse();
        assertThat(service.verify(challenge.id(), " ")).isFalse();
        assertThat(service.verify(challenge.id(), answer)).isFalse();
    }

    @Test
    void createsSliderChallengeWithPngImages() {
        CaptchaChallenge challenge = service.create(CaptchaType.SLIDER);

        assertThat(challenge.id()).isNotBlank().hasSize(32);
        assertThat(challenge.type()).isEqualTo(CaptchaType.SLIDER);
        assertThat(challenge.question()).isNull();
        assertThat(Base64.getDecoder().decode(challenge.backgroundImageBase64()))
                .startsWith(PNG_SIGNATURE)
                .hasSizeGreaterThan(1000);
        assertThat(Base64.getDecoder().decode(challenge.puzzleImageBase64()))
                .startsWith(PNG_SIGNATURE)
                .hasSizeGreaterThan(500);
        assertThat(storedTarget(challenge.id())).isBetween(0, WIDTH - CaptchaImageRenderer.PUZZLE_SIZE);
    }

    @Test
    void verifiesSliderPositionWithinConfiguredToleranceOnce() {
        CaptchaChallenge challenge = service.create(CaptchaType.SLIDER);
        int target = storedTarget(challenge.id());

        assertThat(service.verifySlider(challenge.id(), target + 4)).isTrue();
        assertThat(service.verifySlider(challenge.id(), target + 4)).isFalse();
    }

    @Test
    void verifiesSliderPositionWithExplicitTolerance() {
        CaptchaChallenge challenge = service.create(CaptchaType.SLIDER);
        int target = storedTarget(challenge.id());

        assertThat(service.verifySlider(challenge.id(), target - 2, 2)).isTrue();
    }

    @Test
    void rejectsSliderPositionOutsideToleranceAndConsumesChallenge() {
        CaptchaChallenge challenge = service.create(CaptchaType.SLIDER);
        int target = storedTarget(challenge.id());

        assertThat(service.verifySlider(challenge.id(), target + 5, 4)).isFalse();
        assertThat(service.verifySlider(challenge.id(), target, 4)).isFalse();
    }

    @Test
    void rejectsInvalidSliderTolerance() {
        CaptchaChallenge challenge = service.create(CaptchaType.SLIDER);
        int target = storedTarget(challenge.id());

        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.verifySlider(challenge.id(), target, 0))
                .withMessage("tolerance must be between 1 and 10 but was 0");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.verifySlider(challenge.id(), target, 11))
                .withMessage("tolerance must be between 1 and 10 but was 11");
        assertThat(service.verifySlider(challenge.id(), target, 4)).isTrue();
    }

    @Test
    void rejectsBlankSliderId() {
        assertThat(service.verifySlider(null, 10)).isFalse();
        assertThat(service.verifySlider(" ", 10)).isFalse();
    }

    @Test
    void rejectsExpiredArithmeticChallenge() {
        CaptchaChallenge challenge = service.create(CaptchaType.ARITHMETIC);
        String answer = arithmeticAnswer(challenge.question());
        CaptchaService laterService =
                service(Clock.fixed(NOW.plus(TTL).plusMillis(1), ZoneOffset.UTC), PROPERTIES);

        assertThat(laterService.verify(challenge.id(), answer)).isFalse();
    }

    @Test
    void rejectsExpiredSliderChallenge() {
        CaptchaChallenge challenge = service.create(CaptchaType.SLIDER);
        int target = storedTarget(challenge.id());
        CaptchaService laterService =
                service(Clock.fixed(NOW.plus(TTL).plusMillis(1), ZoneOffset.UTC), PROPERTIES);

        assertThat(laterService.verifySlider(challenge.id(), target)).isFalse();
    }

    @Test
    void rejectsDisabledChallengeTypes() {
        CaptchaService disabledArithmetic = service(Clock.fixed(NOW, ZoneOffset.UTC), properties(false, true));
        CaptchaService disabledSlider = service(Clock.fixed(NOW, ZoneOffset.UTC), properties(true, false));

        assertThatThrownBy(() -> disabledArithmetic.create(CaptchaType.ARITHMETIC))
                .isInstanceOf(CaptchaTypeDisabledException.class)
                .hasMessage("captcha type ARITHMETIC is disabled");
        assertThatThrownBy(() -> disabledSlider.create(CaptchaType.SLIDER))
                .isInstanceOf(CaptchaTypeDisabledException.class)
                .hasMessage("captcha type SLIDER is disabled");
        assertThat(disabledSlider.create(CaptchaType.ARITHMETIC).question()).isNotBlank();
    }

    @Test
    void rejectsMissingChallengeType() {
        assertThatNullPointerException()
                .isThrownBy(() -> service.create(null))
                .withMessage("type must not be null");
    }

    private CaptchaService service(Clock clock, CaptchaProperties properties) {
        CaptchaImageRenderer renderer = new CaptchaImageRenderer(
                cryptoFacade.randomTokens(), properties.image().width(), properties.image().height());
        return new CaptchaService(
                cache,
                cryptoFacade.digests(),
                cryptoFacade.randomTokens(),
                cryptoFacade.constantTime(),
                properties,
                clock,
                renderer);
    }

    private static CaptchaProperties properties(boolean arithmeticEnabled, boolean sliderEnabled) {
        return new CaptchaProperties(
                TTL,
                new CaptchaProperties.Arithmetic(arithmeticEnabled),
                new CaptchaProperties.Slider(sliderEnabled, 4),
                new CaptchaProperties.Image(WIDTH, HEIGHT));
    }

    private int storedTarget(String challengeId) {
        CacheKey key = sliderKey(challengeId);
        return cache.get(key, StoredTarget.class).orElseThrow().x();
    }

    private CacheKey arithmeticKey(String challengeId) {
        return CacheKey.versioned(
                1, "captcha", "arithmetic_challenge", cryptoFacade.digests().sha256Hex(challengeId));
    }

    private CacheKey sliderKey(String challengeId) {
        return CacheKey.versioned(1, "captcha", "slider_challenge", cryptoFacade.digests().sha256Hex(challengeId));
    }

    private static String arithmeticAnswer(String question) {
        Matcher matcher = QUESTION.matcher(question);
        if (!matcher.matches()) {
            throw new AssertionError("unexpected question: " + question);
        }
        int left = Integer.parseInt(matcher.group(1));
        int right = Integer.parseInt(matcher.group(3));
        return Integer.toString(matcher.group(2).equals("+") ? left + right : left - right);
    }
}