package cn.tolim.brainid.communal.authentication.otp.autoconfigure;

import cn.tolim.brainid.communal.authentication.otp.notification.SmsNotificationSender;
import cn.tolim.brainid.communal.authentication.otp.notification.SmtpNotificationSender;
import cn.tolim.brainid.communal.authentication.otp.sms.SmsOtpAuthnService;
import cn.tolim.brainid.communal.authentication.otp.sms.autoconfigure.SmsAutoConfiguration;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.cnf.service.CnfEmailSendersService;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.notification.NotificationSender;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

@AutoConfiguration(after = SmsAutoConfiguration.class)
public class NotificationDeliveryAutoConfiguration {

    @Bean
    NotificationSender smtpNotificationSender(CnfEmailSendersService emailSendersService,
                                              PasswordReciprocal passwordReciprocal) {
        return new SmtpNotificationSender(emailSendersService, passwordReciprocal);
    }

    @Bean
    NotificationSender smsNotificationSender(SmsOtpAuthnService smsOtpAuthnService,
                                             UserInfoService userInfoService,
                                             @Value("${brainid.notification.sms.template-code:}")
                                             String templateCode,
                                             @Value("${brainid.notification.sms.template-param:content}")
                                             String templateParam) {
        return new SmsNotificationSender(smsOtpAuthnService, userInfoService, templateCode,
                templateParam);
    }
}