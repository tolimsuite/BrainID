package cn.tolim.brainid.communal.authentication.otp.notification;

import cn.tolim.brainid.communal.core.constant.web.ConstsBoolean;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.cnf.entity.CnfEmailSenders;
import cn.tolim.brainid.communal.data.cnf.service.CnfEmailSendersService;
import cn.tolim.brainid.communal.data.notification.NotificationChannel;
import cn.tolim.brainid.communal.data.notification.NotificationDeliveryException;
import cn.tolim.brainid.communal.data.notification.NotificationSender;
import org.apache.commons.lang3.StringUtils;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import java.util.Properties;

public class SmtpNotificationSender implements NotificationSender {

    private final CnfEmailSendersService emailSendersService;
    private final PasswordReciprocal passwordReciprocal;

    public SmtpNotificationSender(CnfEmailSendersService emailSendersService,
                                  PasswordReciprocal passwordReciprocal) {
        this.emailSendersService = emailSendersService;
        this.passwordReciprocal = passwordReciprocal;
    }

    @Override
    public NotificationChannel channel() {
        return NotificationChannel.EMAIL;
    }

    @Override
    public void send(String instId, String recipient, String subject, String body) {
        CnfEmailSenders emailSender = emailSendersService.findById(instId);
        if (emailSender == null || StringUtils.isBlank(emailSender.getSmtpHost())) {
            throw new NotificationDeliveryException("EMAIL_PROVIDER_UNAVAILABLE",
                    "No email sender is configured for the institution");
        }
        JavaMailSenderImpl mailSender = new JavaMailSenderImpl();
        boolean authenticated = StringUtils.isNotBlank(emailSender.getAccount());
        if (authenticated) {
            mailSender.setUsername(emailSender.getAccount());
            mailSender.setPassword(passwordReciprocal.decoder(emailSender.getCredentials()));
        }
        Properties properties = new Properties();
        properties.put("mail.smtp.auth", String.valueOf(authenticated));
        properties.put("mail.smtp.ssl.enable",
                String.valueOf(ConstsBoolean.isTrue(emailSender.getSslSwitch())));
        properties.put("mail.smtp.socketFactory.class", "javax.net.ssl.SSLSocketFactory");
        mailSender.setJavaMailProperties(properties);
        mailSender.setHost(emailSender.getSmtpHost());
        mailSender.setPort(emailSender.getPort());

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(StringUtils.isBlank(emailSender.getSender())
                ? emailSender.getAccount() : emailSender.getSender());
        message.setTo(recipient);
        message.setSubject(subject == null ? "" : subject);
        message.setText(body);
        try {
            mailSender.send(message);
        } catch (MailException exception) {
            throw new NotificationDeliveryException("NOTIFICATION_SEND_FAILED",
                    "Email could not be delivered", exception);
        }
    }
}