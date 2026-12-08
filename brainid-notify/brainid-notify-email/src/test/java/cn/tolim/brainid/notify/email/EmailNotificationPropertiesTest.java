package cn.tolim.brainid.notify.email;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class EmailNotificationPropertiesTest {

    private static final String FROM = "no-reply@example.com";

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(TestConfiguration.class);

    @Test
    void bindsDefaults() {
        runner.withPropertyValues("brainid.notify.email.from=" + FROM)
                .run(context -> {
                    EmailNotificationProperties properties = context.getBean(EmailNotificationProperties.class);

                    assertThat(properties.from()).isEqualTo(FROM);
                    assertThat(properties.defaultSubject()).isEqualTo("BrainID notification");
                });
    }

    @Test
    void bindsOverrides() {
        runner.withPropertyValues(
                        "brainid.notify.email.from=security@example.com",
                        "brainid.notify.email.default-subject=Sign-in notice")
                .run(context -> {
                    EmailNotificationProperties properties = context.getBean(EmailNotificationProperties.class);

                    assertThat(properties.from()).isEqualTo("security@example.com");
                    assertThat(properties.defaultSubject()).isEqualTo("Sign-in notice");
                });
    }

    @Test
    void rejectsBlankFrom() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new EmailNotificationProperties("  ", "BrainID notification"))
                .withMessage("brainid.notify.email.from must not be blank");
    }

    @Test
    void failsStartupWithoutFrom() {
        runner.run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure())
                    .hasStackTraceContaining("brainid.notify.email.from must not be blank");
        });
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(EmailNotificationProperties.class)
    static class TestConfiguration {
    }
}