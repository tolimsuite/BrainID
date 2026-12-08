package cn.tolim.brainid.notify.core.config;

import java.util.List;

import cn.tolim.brainid.notify.core.NotificationSender;
import cn.tolim.brainid.notify.core.NotificationService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class NotificationConfiguration {

    @Bean
    public NotificationService notificationService(List<NotificationSender> senders) {
        return new NotificationService(senders);
    }
}