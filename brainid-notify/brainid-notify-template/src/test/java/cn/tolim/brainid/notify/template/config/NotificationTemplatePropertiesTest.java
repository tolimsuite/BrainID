package cn.tolim.brainid.notify.template.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.Collections;
import java.util.Map;

import cn.tolim.brainid.notify.template.config.NotificationTemplateProperties.Definition;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class NotificationTemplatePropertiesTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(TestConfiguration.class);

    @Test
    void defaultsToNoTemplatesWhenNotConfigured() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            NotificationTemplateProperties properties = context.getBean(NotificationTemplateProperties.class);

            assertThat(properties.templates()).isEmpty();
        });
    }

    @Test
    void bindsTemplatesFromConfiguration() {
        runner.withPropertyValues(
                        "brainid.notify.templates.welcome-email.subject=Welcome {name}",
                        "brainid.notify.templates.welcome-email.body=Hello {name}",
                        "brainid.notify.templates.login-code.body=Your code is {code}")
                .run(context -> {
                    NotificationTemplateProperties properties = context.getBean(NotificationTemplateProperties.class);

                    assertThat(properties.templates()).containsOnlyKeys("welcome-email", "login-code");
                    assertThat(properties.templates().get("welcome-email").subject()).isEqualTo("Welcome {name}");
                    assertThat(properties.templates().get("welcome-email").body()).isEqualTo("Hello {name}");
                    assertThat(properties.templates().get("login-code").subject()).isNull();
                    assertThat(properties.templates().get("login-code").body()).isEqualTo("Your code is {code}");
                });
    }

    @Test
    void normalizesNullTemplateMapToEmpty() {
        assertThat(new NotificationTemplateProperties(null).templates()).isEmpty();
    }

    @Test
    void normalizesBlankSubjectToNull() {
        NotificationTemplateProperties properties = new NotificationTemplateProperties(
                Map.of("login-code", new Definition("  ", "Your code is {code}")));

        assertThat(properties.templates().get("login-code").subject()).isNull();
    }

    @Test
    void rejectsBlankTemplateCode() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new NotificationTemplateProperties(
                        Map.of(" ", new Definition(null, "Hello"))))
                .withMessage("brainid.notify.templates template code must not be blank");
    }

    @Test
    void rejectsNullDefinition() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new NotificationTemplateProperties(
                        Collections.singletonMap("welcome-email", null)))
                .withMessage("brainid.notify.templates.welcome-email must not be null");
    }

    @Test
    void rejectsBlankTemplateBody() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new NotificationTemplateProperties(
                        Map.of("welcome-email", new Definition("Welcome", " "))))
                .withMessage("brainid.notify.templates.welcome-email.body must not be blank");
    }

    @Test
    void failsStartupWhenTemplateBodyIsMissing() {
        runner.withPropertyValues("brainid.notify.templates.welcome-email.subject=Welcome")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasRootCauseMessage("brainid.notify.templates.welcome-email.body must not be blank");
                });
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(NotificationTemplateProperties.class)
    static class TestConfiguration {
    }
}