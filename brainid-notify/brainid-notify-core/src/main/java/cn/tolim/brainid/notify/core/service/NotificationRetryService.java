package cn.tolim.brainid.notify.core.service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import cn.tolim.brainid.notify.core.Notification;
import cn.tolim.brainid.notify.core.NotificationService;
import cn.tolim.brainid.notify.core.model.DeliveryStatus;
import cn.tolim.brainid.notify.core.model.NotificationDelivery;
import cn.tolim.brainid.notify.core.model.RetryReport;
import cn.tolim.brainid.notify.core.model.StoredNotification;
import cn.tolim.brainid.notify.core.repository.NotificationDeliveryRepository;
import cn.tolim.brainid.notify.core.repository.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class NotificationRetryService {

    private static final Logger LOGGER = LoggerFactory.getLogger(NotificationRetryService.class);

    private final NotificationRepository notifications;
    private final NotificationDeliveryRepository deliveries;
    private final NotificationService notificationService;
    private final Duration retryDelay;

    public NotificationRetryService(
            NotificationRepository notifications,
            NotificationDeliveryRepository deliveries,
            NotificationService notificationService,
            Duration retryDelay) {
        if (retryDelay == null || retryDelay.isNegative() || retryDelay.isZero()) {
            throw new IllegalArgumentException("retryDelay must be positive");
        }
        this.notifications = notifications;
        this.deliveries = deliveries;
        this.notificationService = notificationService;
        this.retryDelay = retryDelay;
    }

    public RetryReport retryDue(Instant now, int maxAttempts) {
        if (now == null) {
            throw new IllegalArgumentException("now must not be null");
        }
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("maxAttempts must be positive");
        }
        List<NotificationDelivery> due = deliveries.findDue(now, maxAttempts);
        int sent = 0;
        int retrying = 0;
        int failed = 0;
        for (NotificationDelivery delivery : due) {
            DeliveryStatus outcome = retry(delivery, now, maxAttempts);
            switch (outcome) {
                case SUCCESS -> sent++;
                case RETRYING -> retrying++;
                case FAILED -> failed++;
                case PENDING -> throw new IllegalStateException("retry produced a pending delivery: " + delivery.id());
            }
        }
        RetryReport report = new RetryReport(due.size(), sent, retrying, failed);
        LOGGER.debug("notification retry pass completed: due={}, sent={}, retrying={}, failed={}",
                report.due(), report.sent(), report.retrying(), report.failed());
        return report;
    }

    private DeliveryStatus retry(NotificationDelivery delivery, Instant now, int maxAttempts) {
        StoredNotification notification = notifications.findById(delivery.notificationId())
                .orElseThrow(() -> new IllegalStateException(
                        "notification not found for delivery: " + delivery.notificationId()));
        int attempts = delivery.attempts() + 1;
        try {
            notificationService.send(new Notification(
                    delivery.channel(), delivery.recipient(), notification.subject(), notification.body()));
        } catch (RuntimeException exception) {
            return recordFailure(delivery, attempts, exception, now, maxAttempts);
        }
        notifications.markSent(notification.id(), now);
        deliveries.update(delivery.withAttemptResult(DeliveryStatus.SUCCESS, attempts, null, null, now));
        return DeliveryStatus.SUCCESS;
    }

    private DeliveryStatus recordFailure(
            NotificationDelivery delivery, int attempts, RuntimeException exception, Instant now, int maxAttempts) {
        String lastError = FailureMessage.of(exception);
        if (attempts >= maxAttempts) {
            deliveries.update(delivery.withAttemptResult(DeliveryStatus.FAILED, attempts, lastError, null, now));
            notifications.markFailed(delivery.notificationId());
            return DeliveryStatus.FAILED;
        }
        deliveries.update(delivery.withAttemptResult(
                DeliveryStatus.RETRYING, attempts, lastError, now.plus(retryDelay), now));
        return DeliveryStatus.RETRYING;
    }
}