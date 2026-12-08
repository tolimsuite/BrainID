package cn.tolim.brainid.notify.sms;

import cn.tolim.brainid.notify.core.NotificationSender;
import com.tencentcloudapi.common.Credential;
import com.tencentcloudapi.common.profile.ClientProfile;
import com.tencentcloudapi.common.profile.HttpProfile;
import com.tencentcloudapi.sms.v20210111.SmsClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "brainid.notify.sms", name = "secret-id")
@EnableConfigurationProperties(TencentSmsNotificationProperties.class)
public class SmsNotificationConfiguration {

    @Bean
    public SmsClient tencentSmsClient(TencentSmsNotificationProperties properties) {
        HttpProfile httpProfile = new HttpProfile();
        httpProfile.setEndpoint(properties.endpoint());
        ClientProfile clientProfile = new ClientProfile();
        clientProfile.setHttpProfile(httpProfile);
        Credential credential = new Credential(properties.secretId(), properties.secretKey());
        return new SmsClient(credential, properties.region(), clientProfile);
    }

    @Bean
    public TencentSmsInvoker tencentSmsInvoker(SmsClient smsClient) {
        return smsClient::SendSms;
    }

    @Bean
    public NotificationSender tencentSmsNotificationSender(
            TencentSmsInvoker tencentSmsInvoker, TencentSmsNotificationProperties properties) {
        return new TencentSmsNotificationSender(tencentSmsInvoker, properties);
    }
}