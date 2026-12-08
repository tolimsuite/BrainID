package cn.tolim.brainid.notify.template.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.util.Map;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.notify.core.NotificationChannel;
import cn.tolim.brainid.notify.core.NotificationSender;
import cn.tolim.brainid.notify.core.config.NotificationConfiguration;
import cn.tolim.brainid.notify.core.error.NotifyErrorCodes;
import cn.tolim.brainid.notify.core.template.TemplateRenderer;
import cn.tolim.brainid.notify.core.template.TemplateStore;
import cn.tolim.brainid.notify.core.template.TemplatedNotificationService;
import cn.tolim.brainid.notify.template.render.PlaceholderTemplateRenderer;
import cn.tolim.brainid.notify.template.store.InMemoryTemplateStore;
import cn.tolim.brainid.notify.template.support.RecordingNotificationSender;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class TemplateNotificationConfigurationTest {

    private final RecordingNotificationSender sender = new RecordingNotificationSender(NotificationChannel.EMAIL);

    @Test
    void registersTemplateRendererStoreAndService() {
        runner().run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(TemplateRenderer.class);
            assertThat(context).hasSingleBean(TemplateStore.class);
            assertThat(context).hasSingleBean(TemplatedNotificationService.class);
            assertThat(context.getBean(TemplateRenderer.class)).isInstanceOf(PlaceholderTemplateRenderer.class);
            assertThat(context.getBean(TemplateStore.class)).isInstanceOf(InMemoryTemplateStore.class);
        });
    }

    @Test
    void requiresNotificationServiceFromNotifyCore() {
        new ApplicationContextRunner()
                .withUserConfiguration(TemplateNotificationConfiguration.class)
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasRootCauseInstanceOf(NoSuchBeanDefinitionException.class);
                });
    }

    @Test
    void rendersSubjectAndBodyAndSendsNotification() {
        runner().withPropertyValues(
                        "brainid.notify.templates.welcome-email.subject=Welcome {name}",
                        "brainid.notify.templates.welcome-email.body=Hello {name}, your code is {code}")
                .run(context -> {
                    context.getBean(TemplatedNotificationService.class)
                            .send("welcome-email", NotificationChannel.EMAIL, "user@example.com",
                                    Map.of("name", "Alice", "code", "798213"));

                    assertThat(sender.received()).singleElement().satisfies(notification -> {
                        assertThat(notification.channel()).isEqualTo(NotificationChannel.EMAIL);
                        assertThat(notification.recipient()).isEqualTo("user@example.com");
                        assertThat(notification.subject()).isEqualTo("Welcome Alice");
                        assertThat(notification.body()).isEqualTo("Hello Alice, your code is 798213");
                    });
                });
    }

    @Test
    void sendsTemplateWithoutSubject() {
        runner().withPropertyValues(
                        "brainid.notify.templates.login-code.subject=",
                        "brainid.notify.templates.login-code.body=Your code is {code}")
                .run(context -> {
                    context.getBean(TemplatedNotificationService.class)
                            .send("login-code", NotificationChannel.EMAIL, "user@example.com",
                                    Map.of("code", "798213"));

                    assertThat(sender.received()).singleElement().satisfies(notification -> {
                        assertThat(notification.subject()).isNull();
                        assertThat(notification.body()).isEqualTo("Your code is 798213");
                    });
                });
    }

    @Test
    void rejectsUnknownTemplateCode() {
        runner().run(context -> {
            TemplatedNotificationService service = context.getBean(TemplatedNotificationService.class);

            assertThatExceptionOfType(NotFoundException.class)
                    .isThrownBy(() -> service.send(
                            "missing", NotificationChannel.EMAIL, "user@example.com", Map.of()))
                    .satisfies(exception -> assertThat(exception.getCode())
                            .isEqualTo(NotifyErrorCodes.NOTIFICATION_TEMPLATE_NOT_FOUND));
            assertThat(sender.received()).isEmpty();
        });
    }

    private ApplicationContextRunner runner() {
        return new ApplicationContextRunner()
                .withUserConfiguration(NotificationConfiguration.class, TemplateNotificationConfiguration.class)
                .withBean(NotificationSender.class, () -> sender);
    }
}