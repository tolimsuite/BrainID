package cn.tolim.brainid.authentication.email.sender;

import cn.tolim.brainid.authentication.core.domain.CodeChannel;
import cn.tolim.brainid.authentication.core.service.VerificationCodeSender;
import cn.tolim.brainid.authentication.email.config.EmailCodeProperties;
import cn.tolim.brainid.notify.core.Notification;
import cn.tolim.brainid.notify.core.NotificationChannel;
import cn.tolim.brainid.notify.core.NotificationSender;

public final class EmailCodeSender implements VerificationCodeSender {

    private final NotificationSender notificationSender;
    private final EmailCodeProperties properties;

    public EmailCodeSender(NotificationSender notificationSender, EmailCodeProperties properties) {
        this.notificationSender = notificationSender;
        this.properties = properties;
    }

    @Override
    public CodeChannel channel() {
        return CodeChannel.EMAIL;
    }

    @Override
    public void send(String normalizedSubject, String code) {
        if (normalizedSubject == null || normalizedSubject.isBlank()) {
            throw new IllegalArgumentException("normalizedSubject must not be blank");
        }
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("code must not be blank");
        }
        notificationSender.send(new Notification(
                NotificationChannel.EMAIL,
                normalizedSubject,
                properties.subject(),
                properties.renderBody(code)));
    }
}