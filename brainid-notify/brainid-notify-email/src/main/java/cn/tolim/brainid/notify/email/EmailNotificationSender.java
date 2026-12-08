package cn.tolim.brainid.notify.email;

import cn.tolim.brainid.notify.core.Notification;
import cn.tolim.brainid.notify.core.NotificationChannel;
import cn.tolim.brainid.notify.core.NotificationSender;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

public final class EmailNotificationSender implements NotificationSender {

    private final JavaMailSender mailSender;
    private final EmailNotificationProperties properties;

    public EmailNotificationSender(JavaMailSender mailSender, EmailNotificationProperties properties) {
        this.mailSender = mailSender;
        this.properties = properties;
    }

    @Override
    public NotificationChannel channel() {
        return NotificationChannel.EMAIL;
    }

    @Override
    public void send(Notification notification) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(properties.from());
        message.setTo(notification.recipient());
        message.setSubject(notification.subject() == null ? properties.defaultSubject() : notification.subject());
        message.setText(notification.body());
        mailSender.send(message);
    }
}