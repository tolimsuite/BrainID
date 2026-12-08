package cn.tolim.brainid.notify.template.config;

import cn.tolim.brainid.notify.core.NotificationService;
import cn.tolim.brainid.notify.core.template.LocalizedTemplateStore;
import cn.tolim.brainid.notify.core.template.LocalizedTemplatedNotificationService;
import cn.tolim.brainid.notify.core.template.TemplateProvider;
import cn.tolim.brainid.notify.core.template.TemplateRenderer;
import cn.tolim.brainid.notify.template.persistence.MybatisLocalizedTemplateStore;
import cn.tolim.brainid.notify.template.persistence.NotificationTemplateMapper;
import cn.tolim.brainid.notify.template.provider.DatabaseTemplateProvider;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@MapperScan(basePackageClasses = NotificationTemplateMapper.class)
public class NotificationTemplateDatabaseConfiguration {

    @Bean
    public LocalizedTemplateStore localizedTemplateStore(NotificationTemplateMapper templates) {
        return new MybatisLocalizedTemplateStore(templates);
    }

    @Bean
    public TemplateProvider databaseTemplateProvider(LocalizedTemplateStore localizedTemplateStore) {
        return new DatabaseTemplateProvider(localizedTemplateStore);
    }

    @Bean
    public LocalizedTemplatedNotificationService localizedTemplatedNotificationService(
            NotificationService notificationService, TemplateProvider templateProvider, TemplateRenderer templateRenderer) {
        return new LocalizedTemplatedNotificationService(notificationService, templateProvider, templateRenderer);
    }
}