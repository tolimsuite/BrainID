package cn.tolim.brainid.notify.core;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class NotificationService {

    private final Map<NotificationChannel, NotificationSender> senders;

    public NotificationService(List<NotificationSender> senders) {
        this.senders = senders.stream().collect(Collectors.toUnmodifiableMap(
                NotificationSender::channel, Function.identity(), NotificationService::duplicateSender));
    }

    public void send(Notification notification) {
        sender(notification.channel()).send(notification);
    }

    private NotificationSender sender(NotificationChannel channel) {
        NotificationSender sender = senders.get(channel);
        if (sender == null) {
            throw new IllegalStateException("no notification sender for channel " + channel);
        }
        return sender;
    }

    private static NotificationSender duplicateSender(NotificationSender first, NotificationSender second) {
        throw new IllegalArgumentException("duplicate notification sender for channel " + first.channel());
    }
}