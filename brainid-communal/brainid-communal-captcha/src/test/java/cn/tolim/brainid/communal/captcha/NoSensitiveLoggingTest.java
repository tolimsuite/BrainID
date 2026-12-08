package cn.tolim.brainid.communal.captcha;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import cn.tolim.brainid.communal.captcha.config.CaptchaProperties;
import cn.tolim.brainid.communal.captcha.domain.CaptchaChallenge;
import cn.tolim.brainid.communal.captcha.domain.CaptchaType;
import cn.tolim.brainid.communal.captcha.image.CaptchaImageRenderer;
import cn.tolim.brainid.communal.captcha.service.CaptchaService;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.test.cache.InMemoryCache;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

class NoSensitiveLoggingTest {

    private static final Instant NOW = Instant.parse("2026-01-02T03:04:05Z");
    private static final CaptchaProperties PROPERTIES = new CaptchaProperties(
            Duration.ofMinutes(2),
            new CaptchaProperties.Arithmetic(true),
            new CaptchaProperties.Slider(true, 4),
            new CaptchaProperties.Image(320, 160));

    private static CryptoFacade cryptoFacade;

    private final Logger moduleLogger =
            (Logger) LoggerFactory.getLogger("cn.tolim.brainid.communal.captcha");
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();

    @BeforeAll
    static void createCryptoFacade() {
        cryptoFacade = CryptoFacade.create();
    }

    @AfterAll
    static void closeCryptoFacade() {
        cryptoFacade.close();
    }

    @BeforeEach
    void attachAppender() {
        appender.start();
        moduleLogger.addAppender(appender);
    }

    @AfterEach
    void detachAppender() {
        moduleLogger.detachAppender(appender);
        appender.stop();
    }

    @Test
    void emitsNoLogEventsWhileIssuingAndVerifyingChallenges() {
        InMemoryCache cache = new InMemoryCache();
        CaptchaService service = new CaptchaService(
                cache,
                cryptoFacade.digests(),
                cryptoFacade.randomTokens(),
                cryptoFacade.constantTime(),
                PROPERTIES,
                Clock.fixed(NOW, ZoneOffset.UTC),
                new CaptchaImageRenderer(cryptoFacade.randomTokens(), 320, 160));

        CaptchaChallenge arithmetic = service.create(CaptchaType.ARITHMETIC);
        assertThat(service.verify(arithmetic.id(), "not-a-number")).isFalse();
        CaptchaChallenge slider = service.create(CaptchaType.SLIDER);
        assertThat(service.verifySlider(slider.id(), Integer.MIN_VALUE)).isFalse();

        assertThat(appender.list).isEmpty();
    }
}