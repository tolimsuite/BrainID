package cn.tolim.brainid.communal.data.notification;

public interface NotificationSender {

    NotificationChannel channel();

    void send(String instId, String recipient, String subject, String body);
}