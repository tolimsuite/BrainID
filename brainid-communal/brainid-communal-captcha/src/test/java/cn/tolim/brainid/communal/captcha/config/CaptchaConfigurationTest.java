package cn.tolim.brainid.communal.captcha.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.ZoneOffset;

import cn.tolim.brainid.communal.cache.store.Cache;
import cn.tolim.brainid.communal.captcha.domain.CaptchaType;
import cn.tolim.brainid.communal.captcha.error.CaptchaTypeDisabledException;
import cn.tolim.brainid.communal.captcha.image.CaptchaImageRenderer;
import cn.tolim.brainid.communal.captcha.service.CaptchaService;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.test.cache.InMemoryCache;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class CaptchaConfigurationTest {

    private final CryptoFacade cryptoFacade = CryptoFacade.create();

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(CaptchaConfiguration.class)
            .withBean(Cache.class, InMemoryCache::new)
            .withBean(CryptoFacade.class, () -> cryptoFacade);

    @AfterEach
    void closeCryptoFacade() {
        cryptoFacade.close();
    }

    @Test
    void exposesCaptchaBeans() {
        runner.run(context -> {
            assertThat(context).hasSingleBean(CaptchaService.class);
            assertThat(context).hasSingleBean(CaptchaImageRenderer.class);
            assertThat(context).hasSingleBean(Clock.class);
            assertThat(context.getBean(Clock.class).getZone()).isEqualTo(ZoneOffset.UTC);

            CaptchaService service = context.getBean(CaptchaService.class);
            assertThat(service.create(CaptchaType.ARITHMETIC).question()).matches("\\d [+-] \\d = \\?");
            assertThat(service.create(CaptchaType.SLIDER).puzzleImageBase64()).isNotBlank();
        });
    }

    @Test
    void honorsDisabledChallengeTypeProperties() {
        runner.withPropertyValues("brainid.captcha.slider.enabled=false")
                .run(context -> {
                    CaptchaService service = context.getBean(CaptchaService.class);

                    assertThatThrownBy(() -> service.create(CaptchaType.SLIDER))
                            .isInstanceOf(CaptchaTypeDisabledException.class)
                            .hasMessage("captcha type SLIDER is disabled");
                });
    }
}