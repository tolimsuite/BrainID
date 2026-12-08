package cn.tolim.brainid.authentication.sms.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import cn.tolim.brainid.authentication.core.domain.CodeChannel;
import cn.tolim.brainid.authentication.core.service.VerificationCodeSender;
import cn.tolim.brainid.authentication.sms.provider.SmsCodeSender;
import cn.tolim.brainid.notify.core.NotificationSender;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

class SmsCodeConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(SmsCodeConfiguration.class, SenderConfiguration.class);

    @Test
    void wiresNotificationBackedSmsCodeSender() {
        runner.run(context -> {
            VerificationCodeSender sender = context.getBean(VerificationCodeSender.class);

            assertThat(sender).isInstanceOf(SmsCodeSender.class);
            assertThat(sender.channel()).isEqualTo(CodeChannel.SMS);
        });
    }

    @Configuration(proxyBeanMethods = false)
    static class SenderConfiguration {

        @Bean("tencentSmsNotificationSender")
        NotificationSender tencentSmsNotificationSender() {
            return mock(NotificationSender.class);
        }
    }
}