package cn.tolim.brainid.communal.captcha.config;

import java.time.Clock;

import cn.tolim.brainid.communal.cache.store.Cache;
import cn.tolim.brainid.communal.captcha.image.CaptchaImageRenderer;
import cn.tolim.brainid.communal.captcha.service.CaptchaService;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(CaptchaProperties.class)
public class CaptchaConfiguration {

    @Bean
    @ConditionalOnMissingBean(Clock.class)
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public CaptchaImageRenderer captchaImageRenderer(CryptoFacade cryptoFacade, CaptchaProperties properties) {
        return new CaptchaImageRenderer(
                cryptoFacade.randomTokens(), properties.image().width(), properties.image().height());
    }

    @Bean
    public CaptchaService captchaService(
            Cache cache,
            CryptoFacade cryptoFacade,
            CaptchaProperties properties,
            Clock clock,
            CaptchaImageRenderer captchaImageRenderer) {
        return new CaptchaService(
                cache,
                cryptoFacade.digests(),
                cryptoFacade.randomTokens(),
                cryptoFacade.constantTime(),
                properties,
                clock,
                captchaImageRenderer);
    }
}