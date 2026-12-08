package cn.tolim.brainid.authentication.email.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import cn.tolim.brainid.authentication.core.domain.CodeChannel;
import cn.tolim.brainid.authentication.core.service.VerificationCodeSender;
import cn.tolim.brainid.authentication.email.sender.EmailCodeSender;
import cn.tolim.brainid.notify.core.NotificationSender;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

class EmailCodeConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(EmailCodeConfiguration.class, SenderConfiguration.class)
            .withPropertyValues("spring.mail.host=localhost");

    @Test
    void registersEmailCodeSender() {
        runner.run(context -> {
            VerificationCodeSender sender = context.getBean(VerificationCodeSender.class);

            assertThat(sender).isInstanceOf(EmailCodeSender.class);
            assertThat(sender.channel()).isEqualTo(CodeChannel.EMAIL);
        });
    }

    @Test
    void bindsEmailCodePropertiesAlongsideSender() {
        runner.withPropertyValues("brainid.authentication.email.subject=Sign-in code")
                .run(context -> assertThat(context.getBean(EmailCodeProperties.class).subject())
                        .isEqualTo("Sign-in code"));
    }

    @Test
    void staysDisabledWithoutMailHost() {
        new ApplicationContextRunner()
                .withUserConfiguration(EmailCodeConfiguration.class, SenderConfiguration.class)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(VerificationCodeSender.class);
                });
    }

    @Configuration(proxyBeanMethods = false)
    static class SenderConfiguration {

        @Bean("emailNotificationSender")
        NotificationSender emailNotificationSender() {
            return mock(NotificationSender.class);
        }
    }
}