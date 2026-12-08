package cn.tolim.brainid.notify.sms;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.notify.core.NotificationChannel;
import cn.tolim.brainid.notify.core.NotificationSender;
import com.tencentcloudapi.sms.v20210111.SmsClient;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class SmsNotificationConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(SmsNotificationConfiguration.class)
            .withPropertyValues(
                    "brainid.notify.sms.secret-id=test-secret-id",
                    "brainid.notify.sms.secret-key=test-secret-key",
                    "brainid.notify.sms.sdk-app-id=test-sdk-app-id",
                    "brainid.notify.sms.sign-name=TestSign",
                    "brainid.notify.sms.template-id=test-template-id");

    @Test
    void wiresTencentBackedSmsNotificationSender() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(SmsClient.class);
            assertThat(context).hasSingleBean(TencentSmsInvoker.class);
            NotificationSender sender = context.getBean(NotificationSender.class);
            assertThat(sender).isInstanceOf(TencentSmsNotificationSender.class);
            assertThat(sender.channel()).isEqualTo(NotificationChannel.SMS);
        });
    }

    @Test
    void staysDisabledWithoutCredentials() {
        new ApplicationContextRunner()
                .withUserConfiguration(SmsNotificationConfiguration.class)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(NotificationSender.class);
                });
    }
}