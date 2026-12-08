package cn.tolim.brainid.communal.ratelimit.config;

import java.time.Clock;

import cn.tolim.brainid.communal.cache.store.Cache;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.ratelimit.idempotency.IdempotencyStore;
import cn.tolim.brainid.communal.ratelimit.limit.RateLimiter;
import cn.tolim.brainid.communal.ratelimit.replay.ReplayGuard;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class RateLimitConfiguration {

    @Bean
    @ConditionalOnMissingBean(Clock.class)
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public RateLimiter rateLimiter(Cache cache, CryptoFacade cryptoFacade) {
        return new RateLimiter(cache, cryptoFacade.digests());
    }

    @Bean
    public IdempotencyStore idempotencyStore(Cache cache, CryptoFacade cryptoFacade) {
        return new IdempotencyStore(cache, cryptoFacade.digests());
    }

    @Bean
    public ReplayGuard replayGuard(Cache cache, CryptoFacade cryptoFacade, Clock clock) {
        return new ReplayGuard(cache, cryptoFacade.digests(), clock);
    }
}