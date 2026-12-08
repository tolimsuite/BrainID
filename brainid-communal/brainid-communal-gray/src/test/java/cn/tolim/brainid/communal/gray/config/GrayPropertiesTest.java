package cn.tolim.brainid.communal.gray.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

import cn.tolim.brainid.communal.gray.domain.GrayMode;

class GrayPropertiesTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(TestConfiguration.class);

    @Test
    void bindsDefaults() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            GrayProperties properties = context.getBean(GrayProperties.class);

            assertThat(properties.mode()).isEqualTo(GrayMode.OFF);
            assertThat(properties.percentage()).isZero();
            assertThat(properties.allowList()).isEmpty();
        });
    }

    @Test
    void bindsOverrides() {
        runner.withPropertyValues(
                        "brainid.gray.mode=ALLOWLIST",
                        "brainid.gray.percentage=40",
                        "brainid.gray.allow-list[0]=tenant-a",
                        "brainid.gray.allow-list[1]=tenant-b")
                .run(context -> {
                    GrayProperties properties = context.getBean(GrayProperties.class);

                    assertThat(properties.mode()).isEqualTo(GrayMode.ALLOWLIST);
                    assertThat(properties.percentage()).isEqualTo(40);
                    assertThat(properties.allowList()).containsExactlyInAnyOrder("tenant-a", "tenant-b");
                });
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(GrayProperties.class)
    static class TestConfiguration {
    }
}