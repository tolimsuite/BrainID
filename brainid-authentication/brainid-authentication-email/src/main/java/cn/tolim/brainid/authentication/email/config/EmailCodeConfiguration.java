package cn.tolim.brainid.authentication.email.config;

import cn.tolim.brainid.authentication.core.service.VerificationCodeSender;
import cn.tolim.brainid.authentication.email.sender.EmailCodeSender;
import cn.tolim.brainid.notify.core.NotificationSender;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "spring.mail", name = "host")
@EnableConfigurationProperties(EmailCodeProperties.class)
public class EmailCodeConfiguration {

    @Bean
    public VerificationCodeSender emailCodeSender(
            @Qualifier("emailNotificationSender") NotificationSender notificationSender,
            EmailCodeProperties properties) {
        return new EmailCodeSender(notificationSender, properties);
    }
}