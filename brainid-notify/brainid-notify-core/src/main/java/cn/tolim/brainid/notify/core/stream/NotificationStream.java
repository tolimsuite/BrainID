package cn.tolim.brainid.notify.core.stream;

import java.util.function.Consumer;

import cn.tolim.brainid.notify.core.model.StoredNotification;

// SSE and WebSocket transport wiring lives outside these modules; this SPI only fans out stored notifications
public interface NotificationStream {

    NotificationSubscription subscribe(String recipient, Consumer<StoredNotification> listener);

    void publish(StoredNotification notification);
}