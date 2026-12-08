package cn.tolim.brainid.notify.core.model;

public record NotificationDispatchResult(StoredNotification notification, NotificationDelivery delivery) {

    public NotificationDispatchResult {
        if (notification == null) {
            throw new IllegalArgumentException("notification must not be null");
        }
        if (delivery == null) {
            throw new IllegalArgumentException("delivery must not be null");
        }
        if (delivery.notificationId() != notification.id()) {
            throw new IllegalArgumentException("delivery must belong to the dispatched notification");
        }
    }
}