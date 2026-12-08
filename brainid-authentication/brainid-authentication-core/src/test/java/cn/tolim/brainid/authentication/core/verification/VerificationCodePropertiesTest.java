package cn.tolim.brainid.authentication.core.verification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class VerificationCodePropertiesTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(TestConfiguration.class);

    @Test
    void bindsDefaults() {
        runner.run(context -> {
            VerificationCodeProperties properties = context.getBean(VerificationCodeProperties.class);

            assertThat(properties.maxAttempts()).isEqualTo(5);
            assertThat(properties.resendCooldown()).isEqualTo(Duration.ofSeconds(60));
            assertThat(properties.maxRequests()).isEqualTo(10);
            assertThat(properties.requestWindow()).isEqualTo(Duration.ofHours(1));
        });
    }

    @Test
    void bindsOverrides() {
        runner.withPropertyValues(
                        "brainid.authentication.code.max-attempts=3",
                        "brainid.authentication.code.resend-cooldown=30s",
                        "brainid.authentication.code.max-requests=4",
                        "brainid.authentication.code.request-window=30m")
                .run(context -> {
                    VerificationCodeProperties properties = context.getBean(VerificationCodeProperties.class);

                    assertThat(properties.maxAttempts()).isEqualTo(3);
                    assertThat(properties.resendCooldown()).isEqualTo(Duration.ofSeconds(30));
                    assertThat(properties.maxRequests()).isEqualTo(4);
                    assertThat(properties.requestWindow()).isEqualTo(Duration.ofMinutes(30));
                });
    }

    @Test
    void rejectsNonPositiveAttempts() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new VerificationCodeProperties(0, Duration.ofSeconds(60), 10, Duration.ofHours(1)))
                .withMessage("brainid.authentication.code.max-attempts must be at least 1 but was 0");
    }

    @Test
    void rejectsNonPositiveCooldown() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new VerificationCodeProperties(5, Duration.ZERO, 10, Duration.ofHours(1)))
                .withMessage("brainid.authentication.code.resend-cooldown must be at least 1 millisecond but was PT0S");
    }

    @Test
    void rejectsNonPositiveRequestBudget() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new VerificationCodeProperties(5, Duration.ofSeconds(60), 0, Duration.ofHours(1)))
                .withMessage("brainid.authentication.code.max-requests must be at least 1 but was 0");
    }

    @Test
    void rejectsNonPositiveRequestWindow() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new VerificationCodeProperties(5, Duration.ofSeconds(60), 10, Duration.ofMillis(-1)))
                .withMessage("brainid.authentication.code.request-window must be at least 1 millisecond but was PT-0.001S");
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(VerificationCodeProperties.class)
    static class TestConfiguration {
    }
}