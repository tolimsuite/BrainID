package cn.tolim.brainid.notify.core.config;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.notify.core.Notification;
import cn.tolim.brainid.notify.core.NotificationChannel;
import cn.tolim.brainid.notify.core.NotificationSender;
import cn.tolim.brainid.notify.core.NotificationService;
import cn.tolim.brainid.notify.core.support.RecordingNotificationSender;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class NotificationConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(NotificationConfiguration.class);

    @Test
    void exposesNotificationServiceWiredWithRegisteredSenders() {
        RecordingNotificationSender sender = new RecordingNotificationSender(NotificationChannel.EMAIL);

        runner.withBean(NotificationSender.class, () -> sender)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(NotificationService.class);
                    Notification notification =
                            new Notification(NotificationChannel.EMAIL, "user@example.com", "Welcome", "Hello there");

                    context.getBean(NotificationService.class).send(notification);

                    assertThat(sender.received()).containsExactly(notification);
                });
    }
}