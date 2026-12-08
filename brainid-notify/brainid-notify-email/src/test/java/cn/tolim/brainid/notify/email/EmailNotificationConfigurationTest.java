package cn.tolim.brainid.notify.email;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import cn.tolim.brainid.notify.core.NotificationChannel;
import cn.tolim.brainid.notify.core.NotificationSender;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;

class EmailNotificationConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(EmailNotificationConfiguration.class, MailSenderConfiguration.class)
            .withPropertyValues(
                    "spring.mail.host=localhost",
                    "brainid.notify.email.from=no-reply@example.com");

    @Test
    void registersEmailNotificationSender() {
        runner.run(context -> {
            NotificationSender sender = context.getBean(NotificationSender.class);

            assertThat(sender).isInstanceOf(EmailNotificationSender.class);
            assertThat(sender.channel()).isEqualTo(NotificationChannel.EMAIL);
        });
    }

    @Test
    void staysDisabledWithoutMailHost() {
        new ApplicationContextRunner()
                .withUserConfiguration(EmailNotificationConfiguration.class, MailSenderConfiguration.class)
                .withPropertyValues("brainid.notify.email.from=no-reply@example.com")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(NotificationSender.class);
                });
    }

    @Configuration(proxyBeanMethods = false)
    static class MailSenderConfiguration {

        @Bean
        JavaMailSender javaMailSender() {
            return mock(JavaMailSender.class);
        }
    }
}