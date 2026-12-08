package cn.tolim.brainid.notify.core.support;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import cn.tolim.brainid.notify.core.Notification;
import cn.tolim.brainid.notify.core.NotificationChannel;
import cn.tolim.brainid.notify.core.NotificationSender;

public final class RecordingNotificationSender implements NotificationSender {

    private final NotificationChannel channel;
    private final List<Notification> received = new ArrayList<>();
    private final Deque<RuntimeException> failures = new ArrayDeque<>();

    public RecordingNotificationSender(NotificationChannel channel) {
        this.channel = channel;
    }

    @Override
    public NotificationChannel channel() {
        return channel;
    }

    @Override
    public void send(Notification notification) {
        RuntimeException failure = failures.poll();
        if (failure != null) {
            throw failure;
        }
        received.add(notification);
    }

    public void failNext(RuntimeException failure) {
        failures.add(failure);
    }

    public List<Notification> received() {
        return received;
    }
}