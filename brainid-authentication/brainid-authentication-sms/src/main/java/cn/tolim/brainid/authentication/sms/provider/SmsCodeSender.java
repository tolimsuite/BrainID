package cn.tolim.brainid.authentication.sms.provider;

import cn.tolim.brainid.authentication.core.domain.CodeChannel;
import cn.tolim.brainid.authentication.core.service.VerificationCodeSender;
import cn.tolim.brainid.notify.core.Notification;
import cn.tolim.brainid.notify.core.NotificationChannel;
import cn.tolim.brainid.notify.core.NotificationSender;

public final class SmsCodeSender implements VerificationCodeSender {

    private final NotificationSender notificationSender;

    public SmsCodeSender(NotificationSender notificationSender) {
        this.notificationSender = notificationSender;
    }

    @Override
    public CodeChannel channel() {
        return CodeChannel.SMS;
    }

    @Override
    public void send(String normalizedSubject, String code) {
        if (normalizedSubject == null || normalizedSubject.isBlank()) {
            throw new IllegalArgumentException("phone number must not be blank");
        }
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("verification code must not be blank");
        }
        notificationSender.send(new Notification(NotificationChannel.SMS, normalizedSubject, null, code));
    }
}