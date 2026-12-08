package cn.tolim.brainid.notify.core.config;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.notify.core.stream.InMemoryNotificationStreamRegistry;
import cn.tolim.brainid.notify.core.stream.NotificationStream;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class NotificationStreamConfigurationTest {

    @Test
    void exposesInMemoryNotificationStream() {
        new ApplicationContextRunner()
                .withUserConfiguration(NotificationStreamConfiguration.class)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(NotificationStream.class);
                    assertThat(context.getBean(NotificationStream.class))
                            .isInstanceOf(InMemoryNotificationStreamRegistry.class);
                });
    }
}