package cn.tolim.brainid.communal.captcha.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Objects;
import java.util.Optional;

import cn.tolim.brainid.communal.cache.store.Cache;
import cn.tolim.brainid.communal.captcha.config.CaptchaProperties;
import cn.tolim.brainid.communal.captcha.domain.ArithmeticOperator;
import cn.tolim.brainid.communal.captcha.domain.ArithmeticProblem;
import cn.tolim.brainid.communal.captcha.domain.CaptchaChallenge;
import cn.tolim.brainid.communal.captcha.domain.CaptchaType;
import cn.tolim.brainid.communal.captcha.error.CaptchaTypeDisabledException;
import cn.tolim.brainid.communal.captcha.image.CaptchaImageRenderer;
import cn.tolim.brainid.communal.captcha.image.SliderImages;
import cn.tolim.brainid.communal.captcha.store.CaptchaStore;
import cn.tolim.brainid.communal.captcha.store.StoredAnswer;
import cn.tolim.brainid.communal.captcha.store.StoredTarget;
import cn.tolim.brainid.communal.crypto.comparison.ConstantTime;
import cn.tolim.brainid.communal.crypto.digest.Digests;
import cn.tolim.brainid.communal.crypto.random.RandomTokens;

// challenges are single-use: each verification consumes the stored entry before comparing
public final class CaptchaService {

    private static final int CHALLENGE_ID_BYTES = 16;
    private static final int OPERATOR_BOUND = 2;
    private static final long RANDOM_RANGE = 1L << 31;

    private final CaptchaStore store;
    private final CaptchaImageRenderer renderer;
    private final Digests digests;
    private final ConstantTime constantTime;
    private final RandomTokens randomTokens;
    private final CaptchaProperties properties;
    private final Clock clock;

    public CaptchaService(
            Cache cache,
            Digests digests,
            RandomTokens randomTokens,
            ConstantTime constantTime,
            CaptchaProperties properties,
            Clock clock,
            CaptchaImageRenderer renderer) {
        this.store = new CaptchaStore(cache, digests, properties.ttl());
        this.digests = digests;
        this.randomTokens = randomTokens;
        this.constantTime = constantTime;
        this.properties = properties;
        this.clock = clock;
        this.renderer = renderer;
    }

    public CaptchaChallenge create(CaptchaType type) {
        Objects.requireNonNull(type, "type must not be null");
        requireEnabled(type);
        String id = randomTokens.hex(CHALLENGE_ID_BYTES);
        return switch (type) {
            case ARITHMETIC -> createArithmetic(id);
            case SLIDER -> createSlider(id);
        };
    }

    public boolean verify(String id, String answer) {
        if (id == null || id.isBlank()) {
            return false;
        }
        Optional<StoredAnswer> stored = store.takeAnswer(id);
        if (stored.isEmpty()) {
            return false;
        }
        StoredAnswer entry = stored.get();
        if (isExpired(entry.expiresAt())) {
            return false;
        }
        if (answer == null || answer.isBlank()) {
            return false;
        }
        return constantTime.matches(entry.digest(), digests.sha256Hex(answer));
    }

    public boolean verifySlider(String id, int x) {
        return verifySlider(id, x, properties.slider().tolerance());
    }

    public boolean verifySlider(String id, int x, int tolerance) {
        if (tolerance < CaptchaProperties.Slider.MIN_TOLERANCE
                || tolerance > CaptchaProperties.Slider.MAX_TOLERANCE) {
            throw new IllegalArgumentException("tolerance must be between "
                    + CaptchaProperties.Slider.MIN_TOLERANCE + " and "
                    + CaptchaProperties.Slider.MAX_TOLERANCE + " but was " + tolerance);
        }
        if (id == null || id.isBlank()) {
            return false;
        }
        Optional<StoredTarget> stored = store.takeTarget(id);
        if (stored.isEmpty()) {
            return false;
        }
        StoredTarget target = stored.get();
        if (isExpired(target.expiresAt())) {
            return false;
        }
        return Math.abs((long) x - target.x()) <= tolerance;
    }

    // the stored expiry is authoritative so validity does not depend on cache backend ttl enforcement
    private boolean isExpired(Instant expiresAt) {
        return !expiresAt.isAfter(clock.instant());
    }

    private CaptchaChallenge createArithmetic(String id) {
        ArithmeticProblem problem = randomProblem();
        store.putAnswer(id, new StoredAnswer(digests.sha256Hex(problem.answer()), expiresAt()));
        return new CaptchaChallenge(id, CaptchaType.ARITHMETIC, problem.question(), null, null);
    }

    private CaptchaChallenge createSlider(String id) {
        int targetX = randomBelow(properties.image().width() - CaptchaImageRenderer.PUZZLE_SIZE + 1);
        SliderImages images = renderer.renderSlider(targetX);
        store.putTarget(id, new StoredTarget(targetX, expiresAt()));
        return new CaptchaChallenge(
                id,
                CaptchaType.SLIDER,
                null,
                Base64.getEncoder().encodeToString(images.backgroundPng()),
                Base64.getEncoder().encodeToString(images.puzzlePng()));
    }

    private Instant expiresAt() {
        return clock.instant().plus(properties.ttl());
    }

    private void requireEnabled(CaptchaType type) {
        boolean enabled = switch (type) {
            case ARITHMETIC -> properties.arithmetic().enabled();
            case SLIDER -> properties.slider().enabled();
        };
        if (!enabled) {
            throw new CaptchaTypeDisabledException(type);
        }
    }

    private ArithmeticProblem randomProblem() {
        int first = randomOperand();
        int second = randomOperand();
        ArithmeticOperator operator = randomBelow(OPERATOR_BOUND) == 0
                ? ArithmeticOperator.PLUS
                : ArithmeticOperator.MINUS;
        if (operator == ArithmeticOperator.MINUS) {
            return new ArithmeticProblem(Math.max(first, second), operator, Math.min(first, second));
        }
        return new ArithmeticProblem(first, operator, second);
    }

    private int randomOperand() {
        return ArithmeticProblem.MIN_OPERAND
                + randomBelow(ArithmeticProblem.MAX_OPERAND - ArithmeticProblem.MIN_OPERAND + 1);
    }

    private int randomBelow(int bound) {
        long limit = RANDOM_RANGE - RANDOM_RANGE % bound;
        while (true) {
            long value = nonNegativeInt(randomTokens.bytes(Integer.BYTES));
            if (value < limit) {
                return (int) (value % bound);
            }
        }
    }

    private static long nonNegativeInt(byte[] bytes) {
        long value = 0;
        for (byte current : bytes) {
            value = (value << Byte.SIZE) | (current & 0xFF);
        }
        return value & 0x7FFF_FFFFL;
    }
}