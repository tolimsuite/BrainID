package cn.tolim.brainid.communal.authentication.otp.impl;

import cn.tolim.brainid.communal.authentication.otp.AbstractOtpAuthn;
import cn.tolim.brainid.communal.core.config.EmailConfig;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import java.text.MessageFormat;
import java.util.Properties;

public class MailOtpAuthn extends AbstractOtpAuthn {
    private static final Logger _logger = LoggerFactory.getLogger(MailOtpAuthn.class);

    EmailConfig emailConfig;
    String subject = "One Time PassWord";

    String messageTemplate = "{0} You Token is {1} , it validity in {2}  minutes.";

    public MailOtpAuthn() {
        otpType = OtpTypes.EMAIL;
    }

    public MailOtpAuthn(EmailConfig emailConfig) {
        otpType = OtpTypes.EMAIL;
        this.emailConfig = emailConfig;
    }

    public MailOtpAuthn(EmailConfig emailConfig, String subject, String messageTemplate) {
        otpType = OtpTypes.EMAIL;
        this.emailConfig = emailConfig;
        this.subject = subject;
        this.messageTemplate = messageTemplate;
    }

    @Override
    public boolean produce(UserInfo userInfo) {
        String token = this.genToken(userInfo);
        sendCode(userInfo, token);
        this.optTokenStore.store(
                userInfo,
                token,
                userInfo.getMobile(),
                OtpTypes.EMAIL);
        return true;
    }

    public void sendCode(UserInfo userInfo, String token) {
        try {
            JavaMailSenderImpl javaMailSender = new JavaMailSenderImpl();
            javaMailSender.setUsername(emailConfig.getUsername());
            javaMailSender.setPassword(emailConfig.getPassword());
            Properties properties = new Properties();
            properties.put("mail.smtp.auth", "true");
            properties.put("mail.smtp.ssl.enable", String.valueOf(emailConfig.isSsl()));
            properties.put("mail.smtp.socketFactory.class", "javax.net.ssl.SSLSocketFactory");
            javaMailSender.setJavaMailProperties(properties);
            javaMailSender.setHost(emailConfig.getSmtpHost());
            javaMailSender.setPort(emailConfig.getPort());

            SimpleMailMessage mailMessage = new SimpleMailMessage();
            mailMessage.setFrom(emailConfig.getSender());
            mailMessage.setTo(userInfo.getEmail());
            mailMessage.setSubject(subject);
            mailMessage.setText(
                    MessageFormat.format(
                            messageTemplate, userInfo.getUsername(), token, (interval / 60)));

            javaMailSender.send(mailMessage);

            _logger.debug(
                    "OTP token sent to user " + userInfo.getUsername());
        } catch (Exception e) {
            _logger.error("Unable to produce email OTP for user {}", userInfo.getUsername(), e);
            throw new IllegalStateException(
                    "Unable to produce email OTP for user " + userInfo.getUsername(), e);
        }
    }

    @Override
    public boolean validate(UserInfo userInfo, String token) {
        return this.optTokenStore.validate(userInfo, token, OtpTypes.EMAIL, interval);
    }

    public void setEmailConfig(EmailConfig emailConfig) {
        this.emailConfig = emailConfig;
    }

    public String getSubject() {
        return subject;
    }

    public void setSubject(String subject) {
        this.subject = subject;
    }

    public String getMessageTemplate() {
        return messageTemplate;
    }

    public void setMessageTemplate(String messageTemplate) {
        this.messageTemplate = messageTemplate;
    }

    @Override
    public boolean validate(String sharedSecret, String token) {
        return false;
    }

}
