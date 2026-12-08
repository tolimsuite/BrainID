package cn.tolim.brainid.core.lifecycle.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class LifecyclePropertiesTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(PropertiesConfiguration.class);

    @Test
    void bindsPasswordLifecycleDefaults() {
        runner.run(context -> {
            LifecycleProperties properties = context.getBean(LifecycleProperties.class);

            assertThat(properties.password().maxAge()).isEqualTo(Duration.ofDays(90));
            assertThat(properties.password().historyLength()).isEqualTo(5);
        });
    }

    @Test
    void bindsPasswordLifecycleOverrides() {
        runner.withPropertyValues(
                        "brainid.lifecycle.password.max-age=30d",
                        "brainid.lifecycle.password.history-length=8")
                .run(context -> {
                    LifecycleProperties properties = context.getBean(LifecycleProperties.class);

                    assertThat(properties.password().maxAge()).isEqualTo(Duration.ofDays(30));
                    assertThat(properties.password().historyLength()).isEqualTo(8);
                });
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(LifecycleProperties.class)
    static class PropertiesConfiguration {
    }
}