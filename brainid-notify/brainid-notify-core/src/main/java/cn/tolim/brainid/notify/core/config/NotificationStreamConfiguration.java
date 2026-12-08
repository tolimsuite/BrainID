package cn.tolim.brainid.notify.core.config;

import cn.tolim.brainid.notify.core.stream.InMemoryNotificationStreamRegistry;
import cn.tolim.brainid.notify.core.stream.NotificationStream;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class NotificationStreamConfiguration {

    @Bean
    public NotificationStream notificationStream() {
        return new InMemoryNotificationStreamRegistry();
    }
}