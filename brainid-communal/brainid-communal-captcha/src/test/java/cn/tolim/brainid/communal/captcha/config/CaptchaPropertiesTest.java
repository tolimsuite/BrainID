package cn.tolim.brainid.communal.captcha.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class CaptchaPropertiesTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(TestConfiguration.class);

    @Test
    void bindsDefaults() {
        runner.run(context -> {
            CaptchaProperties properties = context.getBean(CaptchaProperties.class);

            assertThat(properties.ttl()).isEqualTo(Duration.ofMinutes(2));
            assertThat(properties.arithmetic().enabled()).isTrue();
            assertThat(properties.slider().enabled()).isTrue();
            assertThat(properties.slider().tolerance()).isEqualTo(4);
            assertThat(properties.image().width()).isEqualTo(320);
            assertThat(properties.image().height()).isEqualTo(160);
        });
    }

    @Test
    void bindsOverrides() {
        runner.withPropertyValues(
                        "brainid.captcha.ttl=90s",
                        "brainid.captcha.arithmetic.enabled=false",
                        "brainid.captcha.slider.enabled=false",
                        "brainid.captcha.slider.tolerance=6",
                        "brainid.captcha.image.width=400",
                        "brainid.captcha.image.height=200")
                .run(context -> {
                    CaptchaProperties properties = context.getBean(CaptchaProperties.class);

                    assertThat(properties.ttl()).isEqualTo(Duration.ofSeconds(90));
                    assertThat(properties.arithmetic().enabled()).isFalse();
                    assertThat(properties.slider().enabled()).isFalse();
                    assertThat(properties.slider().tolerance()).isEqualTo(6);
                    assertThat(properties.image().width()).isEqualTo(400);
                    assertThat(properties.image().height()).isEqualTo(200);
                });
    }

    @Test
    void rejectsNonPositiveTtl() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CaptchaProperties(Duration.ZERO, arithmetic(), slider(), image()))
                .withMessage("brainid.captcha.ttl must be at least 1 millisecond but was PT0S");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CaptchaProperties(null, arithmetic(), slider(), image()))
                .withMessageContaining("brainid.captcha.ttl");
    }

    @Test
    void rejectsToleranceOutsideRange() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CaptchaProperties.Slider(true, 0))
                .withMessage("brainid.captcha.slider.tolerance must be between 1 and 10 but was 0");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CaptchaProperties.Slider(true, 11))
                .withMessage("brainid.captcha.slider.tolerance must be between 1 and 10 but was 11");
    }

    @Test
    void rejectsImageSizeOutsideRange() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CaptchaProperties.Image(100, 160))
                .withMessage("brainid.captcha.image.width must be between 160 and 1024 but was 100");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CaptchaProperties.Image(320, 40))
                .withMessage("brainid.captcha.image.height must be between 80 and 512 but was 40");
    }

    @Test
    void failsStartupForToleranceOutsideRange() {
        runner.withPropertyValues("brainid.captcha.slider.tolerance=11")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasStackTraceContaining(
                                    "brainid.captcha.slider.tolerance must be between 1 and 10 but was 11");
                });
    }

    private static CaptchaProperties.Arithmetic arithmetic() {
        return new CaptchaProperties.Arithmetic(true);
    }

    private static CaptchaProperties.Slider slider() {
        return new CaptchaProperties.Slider(true, 4);
    }

    private static CaptchaProperties.Image image() {
        return new CaptchaProperties.Image(320, 160);
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(CaptchaProperties.class)
    static class TestConfiguration {
    }
}