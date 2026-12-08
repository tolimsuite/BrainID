package cn.tolim.brainid.notify.core;

public interface NotificationSender {

    NotificationChannel channel();

    void send(Notification notification);
}