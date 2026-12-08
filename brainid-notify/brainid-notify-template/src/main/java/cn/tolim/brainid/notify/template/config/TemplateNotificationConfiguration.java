package cn.tolim.brainid.notify.template.config;

import cn.tolim.brainid.notify.core.NotificationService;
import cn.tolim.brainid.notify.core.template.TemplateRenderer;
import cn.tolim.brainid.notify.core.template.TemplateStore;
import cn.tolim.brainid.notify.core.template.TemplatedNotificationService;
import cn.tolim.brainid.notify.template.render.PlaceholderTemplateRenderer;
import cn.tolim.brainid.notify.template.store.InMemoryTemplateStore;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(NotificationTemplateProperties.class)
public class TemplateNotificationConfiguration {

    @Bean
    public TemplateRenderer placeholderTemplateRenderer() {
        return new PlaceholderTemplateRenderer();
    }

    @Bean
    public TemplateStore inMemoryTemplateStore(NotificationTemplateProperties properties) {
        return new InMemoryTemplateStore(properties);
    }

    @Bean
    public TemplatedNotificationService templatedNotificationService(
            NotificationService notificationService, TemplateStore templateStore, TemplateRenderer templateRenderer) {
        return new TemplatedNotificationService(notificationService, templateStore, templateRenderer);
    }
}