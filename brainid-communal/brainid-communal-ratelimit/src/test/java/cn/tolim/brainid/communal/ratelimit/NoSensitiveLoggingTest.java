package cn.tolim.brainid.communal.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.ratelimit.idempotency.IdempotencyStore;
import cn.tolim.brainid.communal.ratelimit.limit.RateLimitPolicy;
import cn.tolim.brainid.communal.ratelimit.limit.RateLimiter;
import cn.tolim.brainid.communal.ratelimit.replay.ReplayGuard;
import cn.tolim.brainid.communal.test.cache.InMemoryCache;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

class NoSensitiveLoggingTest {

    private static final String SENSITIVE_KEY = "login:alice@example.com";
    private static final RateLimitPolicy POLICY = new RateLimitPolicy(2, Duration.ofMinutes(1));
    private static final Duration CLAIM_TTL = Duration.ofMinutes(5);
    private static final Instant NOW = Instant.parse("2026-01-02T03:04:05Z");
    private static final Duration WINDOW = Duration.ofMinutes(2);

    private static CryptoFacade cryptoFacade;

    private final Logger moduleLogger =
            (Logger) LoggerFactory.getLogger("cn.tolim.brainid.communal.ratelimit");
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();

    @BeforeAll
    static void setUp() {
        cryptoFacade = CryptoFacade.create();
    }

    @AfterAll
    static void tearDown() {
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
    void emitsNoLogEventsWhileHandlingSensitiveKeys() {
        InMemoryCache cache = new InMemoryCache();
        RateLimiter limiter = new RateLimiter(cache, cryptoFacade.digests());
        IdempotencyStore store = new IdempotencyStore(cache, cryptoFacade.digests());
        ReplayGuard guard = new ReplayGuard(cache, cryptoFacade.digests(), Clock.fixed(NOW, ZoneOffset.UTC));

        assertThat(limiter.tryAcquire(SENSITIVE_KEY, POLICY)).isTrue();
        assertThat(store.claim(SENSITIVE_KEY, CLAIM_TTL)).isTrue();
        assertThat(guard.accept(SENSITIVE_KEY, NOW, WINDOW)).isTrue();

        assertThat(appender.list).isEmpty();
    }
}