package cn.tolim.brainid.notify.template.support;

import java.util.ArrayList;
import java.util.List;

import cn.tolim.brainid.notify.core.Notification;
import cn.tolim.brainid.notify.core.NotificationChannel;
import cn.tolim.brainid.notify.core.NotificationSender;

public final class RecordingNotificationSender implements NotificationSender {

    private final NotificationChannel channel;
    private final List<Notification> received = new ArrayList<>();

    public RecordingNotificationSender(NotificationChannel channel) {
        this.channel = channel;
    }

    @Override
    public NotificationChannel channel() {
        return channel;
    }

    @Override
    public void send(Notification notification) {
        received.add(notification);
    }

    public List<Notification> received() {
        return received;
    }
}