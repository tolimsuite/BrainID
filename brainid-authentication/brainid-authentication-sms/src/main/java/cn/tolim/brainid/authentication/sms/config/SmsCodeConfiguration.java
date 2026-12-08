package cn.tolim.brainid.authentication.sms.config;

import cn.tolim.brainid.authentication.core.service.VerificationCodeSender;
import cn.tolim.brainid.authentication.sms.provider.SmsCodeSender;
import cn.tolim.brainid.notify.core.NotificationSender;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class SmsCodeConfiguration {

    @Bean
    public VerificationCodeSender smsCodeSender(
            @Qualifier("tencentSmsNotificationSender") NotificationSender notificationSender) {
        return new SmsCodeSender(notificationSender);
    }
}