package cn.tolim.brainid.communal.event.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class EventPropertiesTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(PropertiesConfiguration.class);

    @Test
    void bindsEventDefaults() {
        runner.run(context -> {
            EventProperties properties = context.getBean(EventProperties.class);

            assertThat(properties.payloadMaxBytes()).isEqualTo(65_536);
            assertThat(properties.retryDelay()).isEqualTo(Duration.ofMinutes(1));
        });
    }

    @Test
    void bindsEventOverrides() {
        runner.withPropertyValues(
                        "brainid.event.payload-max-bytes=2048",
                        "brainid.event.retry-delay=90s")
                .run(context -> {
                    EventProperties properties = context.getBean(EventProperties.class);

                    assertThat(properties.payloadMaxBytes()).isEqualTo(2048);
                    assertThat(properties.retryDelay()).isEqualTo(Duration.ofSeconds(90));
                });
    }

    @Test
    void rejectsNonPositivePayloadLimit() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new EventProperties(0, Duration.ofMinutes(1)))
                .withMessage("brainid.event.payload-max-bytes must be positive");
    }

    @Test
    void rejectsNonPositiveRetryDelay() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new EventProperties(1024, Duration.ZERO))
                .withMessage("brainid.event.retry-delay must be positive");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new EventProperties(1024, null))
                .withMessage("brainid.event.retry-delay must be positive");
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(EventProperties.class)
    static class PropertiesConfiguration {
    }
}