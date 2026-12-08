package cn.tolim.brainid.authentication.email.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class EmailCodePropertiesTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(TestConfiguration.class);

    @Test
    void bindsDefaults() {
        runner.run(context -> {
            EmailCodeProperties properties = context.getBean(EmailCodeProperties.class);

            assertThat(properties.subject()).isEqualTo("BrainID verification code");
            assertThat(properties.bodyTemplate()).isEqualTo("Your verification code is {code}.");
        });
    }

    @Test
    void bindsOverrides() {
        runner.withPropertyValues(
                        "brainid.authentication.email.subject=Sign-in code",
                        "brainid.authentication.email.body-template=Use code {code} to sign in")
                .run(context -> {
                    EmailCodeProperties properties = context.getBean(EmailCodeProperties.class);

                    assertThat(properties.subject()).isEqualTo("Sign-in code");
                    assertThat(properties.bodyTemplate()).isEqualTo("Use code {code} to sign in");
                });
    }

    @Test
    void rendersBodyByReplacingCodePlaceholder() {
        EmailCodeProperties properties = new EmailCodeProperties("Sign-in code", "Digit: {code}.");

        assertThat(properties.renderBody("902110")).isEqualTo("Digit: 902110.");
    }

    @Test
    void rejectsBlankSubject() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new EmailCodeProperties("  ", "Use {code}"))
                .withMessage("brainid.authentication.email.subject must not be blank");
    }

    @Test
    void rejectsBodyTemplateWithoutCodePlaceholder() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new EmailCodeProperties("Sign-in code", "Your code is inside"))
                .withMessage("brainid.authentication.email.body-template must contain the {code} placeholder");
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(EmailCodeProperties.class)
    static class TestConfiguration {
    }
}