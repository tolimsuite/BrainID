package cn.tolim.brainid.notify.core.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import cn.tolim.brainid.notify.core.Notification;
import cn.tolim.brainid.notify.core.NotificationService;
import cn.tolim.brainid.notify.core.model.DeliveryStatus;
import cn.tolim.brainid.notify.core.model.NotificationDelivery;
import cn.tolim.brainid.notify.core.model.NotificationDeliveryDraft;
import cn.tolim.brainid.notify.core.model.NotificationDispatchResult;
import cn.tolim.brainid.notify.core.model.StoredNotification;
import cn.tolim.brainid.notify.core.repository.NotificationDeliveryRepository;
import cn.tolim.brainid.notify.core.repository.NotificationRepository;

public final class NotificationCenter {

    private final NotificationRepository notifications;
    private final NotificationDeliveryRepository deliveries;
    private final NotificationService notificationService;
    private final Clock clock;
    private final Duration retryDelay;

    public NotificationCenter(
            NotificationRepository notifications,
            NotificationDeliveryRepository deliveries,
            NotificationService notificationService,
            Clock clock,
            Duration retryDelay) {
        if (retryDelay == null || retryDelay.isNegative() || retryDelay.isZero()) {
            throw new IllegalArgumentException("retryDelay must be positive");
        }
        this.notifications = notifications;
        this.deliveries = deliveries;
        this.notificationService = notificationService;
        this.clock = clock;
        this.retryDelay = retryDelay;
    }

    // a failed attempt is recorded as RETRYING and reported through the result instead of being rethrown
    public NotificationDispatchResult dispatch(Notification notification) {
        if (notification == null) {
            throw new IllegalArgumentException("notification must not be null");
        }
        StoredNotification stored = notifications.save(notification);
        Instant now = clock.instant();
        try {
            notificationService.send(notification);
        } catch (RuntimeException exception) {
            // sender adapters translate provider failures to unchecked exceptions
            NotificationDelivery delivery = deliveries.append(new NotificationDeliveryDraft(
                    stored.id(),
                    stored.channel(),
                    stored.recipient(),
                    DeliveryStatus.RETRYING,
                    1,
                    FailureMessage.of(exception),
                    now.plus(retryDelay),
                    now));
            return new NotificationDispatchResult(stored, delivery);
        }
        StoredNotification sent = notifications.markSent(stored.id(), now);
        NotificationDelivery delivery = deliveries.append(new NotificationDeliveryDraft(
                sent.id(), sent.channel(), sent.recipient(), DeliveryStatus.SUCCESS, 1, null, null, now));
        return new NotificationDispatchResult(sent, delivery);
    }

    public List<StoredNotification> inbox(String recipient, int limit) {
        if (recipient == null || recipient.isBlank()) {
            throw new IllegalArgumentException("recipient must not be blank");
        }
        if (limit < 1) {
            throw new IllegalArgumentException("limit must be positive");
        }
        return notifications.findInbox(recipient, limit);
    }
}