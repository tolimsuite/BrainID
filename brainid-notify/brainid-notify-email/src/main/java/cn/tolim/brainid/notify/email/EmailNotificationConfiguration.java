package cn.tolim.brainid.notify.email;

import cn.tolim.brainid.notify.core.NotificationSender;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(EmailNotificationProperties.class)
public class EmailNotificationConfiguration {

    @Bean
    public NotificationSender emailNotificationSender(JavaMailSender mailSender,
            EmailNotificationProperties properties) {
        return new EmailNotificationSender(mailSender, properties);
    }
}