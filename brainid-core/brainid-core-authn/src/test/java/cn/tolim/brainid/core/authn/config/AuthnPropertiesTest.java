package cn.tolim.brainid.core.authn.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class AuthnPropertiesTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(TestConfiguration.class);

    @Test
    void bindsDefaults() {
        runner.run(context -> {
            AuthnProperties properties = context.getBean(AuthnProperties.class);

            assertThat(properties.password().minLength()).isEqualTo(12);
            assertThat(properties.password().maxLength()).isEqualTo(128);
            assertThat(properties.lockout().maxAttempts()).isEqualTo(5);
            assertThat(properties.lockout().window()).isEqualTo(Duration.ofMinutes(15));
            assertThat(properties.verificationCode().digits()).isEqualTo(6);
            assertThat(properties.verificationCode().ttl()).isEqualTo(Duration.ofMinutes(10));
        });
    }

    @Test
    void bindsOverrides() {
        runner.withPropertyValues(
                        "brainid.authn.password.min-length=16",
                        "brainid.authn.password.max-length=200",
                        "brainid.authn.lockout.max-attempts=8",
                        "brainid.authn.lockout.window=30m",
                        "brainid.authn.verification-code.digits=8",
                        "brainid.authn.verification-code.ttl=5m")
                .run(context -> {
                    AuthnProperties properties = context.getBean(AuthnProperties.class);

                    assertThat(properties.password().minLength()).isEqualTo(16);
                    assertThat(properties.password().maxLength()).isEqualTo(200);
                    assertThat(properties.lockout().maxAttempts()).isEqualTo(8);
                    assertThat(properties.lockout().window()).isEqualTo(Duration.ofMinutes(30));
                    assertThat(properties.verificationCode().digits()).isEqualTo(8);
                    assertThat(properties.verificationCode().ttl()).isEqualTo(Duration.ofMinutes(5));
                });
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(AuthnProperties.class)
    static class TestConfiguration {
    }
}