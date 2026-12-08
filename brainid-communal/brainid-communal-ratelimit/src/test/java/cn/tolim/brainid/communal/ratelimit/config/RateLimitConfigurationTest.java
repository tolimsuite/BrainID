package cn.tolim.brainid.communal.ratelimit.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;

import cn.tolim.brainid.communal.cache.store.Cache;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.ratelimit.idempotency.IdempotencyStore;
import cn.tolim.brainid.communal.ratelimit.limit.RateLimitPolicy;
import cn.tolim.brainid.communal.ratelimit.limit.RateLimiter;
import cn.tolim.brainid.communal.ratelimit.replay.ReplayGuard;
import cn.tolim.brainid.communal.test.cache.InMemoryCache;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class RateLimitConfigurationTest {

    private final CryptoFacade cryptoFacade = CryptoFacade.create();

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(RateLimitConfiguration.class)
            .withBean(Cache.class, InMemoryCache::new)
            .withBean(CryptoFacade.class, () -> cryptoFacade);

    @AfterEach
    void closeCryptoFacade() {
        cryptoFacade.close();
    }

    @Test
    void exposesClockAndRateLimitServices() {
        runner.run(context -> {
            assertThat(context).hasSingleBean(Clock.class);
            assertThat(context).hasSingleBean(RateLimiter.class);
            assertThat(context).hasSingleBean(IdempotencyStore.class);
            assertThat(context).hasSingleBean(ReplayGuard.class);
            assertThat(context.getBean(Clock.class).getZone()).isEqualTo(ZoneOffset.UTC);

            RateLimiter limiter = context.getBean(RateLimiter.class);
            RateLimitPolicy policy = new RateLimitPolicy(1, Duration.ofMinutes(1));
            assertThat(limiter.tryAcquire("login:user@example.com", policy)).isTrue();
            assertThat(limiter.tryAcquire("login:user@example.com", policy)).isFalse();
        });
    }
}