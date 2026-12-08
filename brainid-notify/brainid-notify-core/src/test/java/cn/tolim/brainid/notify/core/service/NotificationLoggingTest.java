package cn.tolim.brainid.notify.core.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import cn.tolim.brainid.notify.core.Notification;
import cn.tolim.brainid.notify.core.NotificationChannel;
import cn.tolim.brainid.notify.core.NotificationService;
import cn.tolim.brainid.notify.core.model.NotificationStatus;
import cn.tolim.brainid.notify.core.model.StoredNotification;
import cn.tolim.brainid.notify.core.stream.InMemoryNotificationStreamRegistry;
import cn.tolim.brainid.notify.core.support.PostgresNotifyTestSupport;
import cn.tolim.brainid.notify.core.support.RecordingNotificationSender;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

class NotificationLoggingTest extends PostgresNotifyTestSupport {

    private static final Instant NOW = Instant.parse("2026-04-01T08:00:00Z");
    private static final String RECIPIENT = "pii-recipient@example.com";
    private static final String SUBJECT = "pii-subject-value";
    private static final String BODY = "pii-body-value";

    @Test
    void retryPassDoesNotLogNotificationContent() {
        Logger logger = (Logger) LoggerFactory.getLogger(NotificationRetryService.class);
        Level previousLevel = logger.getLevel();
        logger.setLevel(Level.DEBUG);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            RecordingNotificationSender sender = new RecordingNotificationSender(NotificationChannel.EMAIL);
            NotificationService service = new NotificationService(List.of(sender));
            NotificationCenter center = new NotificationCenter(
                    notificationRepository,
                    deliveryRepository,
                    service,
                    Clock.fixed(NOW, ZoneOffset.UTC),
                    Duration.ofMinutes(1));
            sender.failNext(new IllegalStateException("smtp unavailable"));
            center.dispatch(new Notification(NotificationChannel.EMAIL, RECIPIENT, SUBJECT, BODY));
            NotificationRetryService retryService =
                    new NotificationRetryService(notificationRepository, deliveryRepository, service, Duration.ofMinutes(1));
            sender.failNext(new IllegalStateException("smtp unavailable"));

            retryService.retryDue(NOW.plus(Duration.ofMinutes(2)), 3);

            assertThat(appender.list).isNotEmpty();
            assertThat(appender.list).extracting(ILoggingEvent::getFormattedMessage)
                    .anyMatch(message -> message.contains("notification retry pass completed"))
                    .allSatisfy(message -> assertThat(message).doesNotContain(RECIPIENT, SUBJECT, BODY));
        } finally {
            logger.detachAppender(appender);
            logger.setLevel(previousLevel);
        }
    }

    @Test
    void streamListenerFailureDoesNotLogNotificationContent() {
        Logger logger = (Logger) LoggerFactory.getLogger(InMemoryNotificationStreamRegistry.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            InMemoryNotificationStreamRegistry registry = new InMemoryNotificationStreamRegistry();
            registry.subscribe(RECIPIENT, notification -> {
                throw new IllegalStateException("connection closed");
            });

            registry.publish(new StoredNotification(
                    1L, NotificationChannel.EMAIL, RECIPIENT, SUBJECT, BODY, NotificationStatus.SENT, NOW, NOW));

            assertThat(appender.list).singleElement().satisfies(event -> {
                assertThat(event.getFormattedMessage()).isEqualTo("notification stream listener failed");
                assertThat(event.getFormattedMessage()).doesNotContain(RECIPIENT, SUBJECT, BODY);
            });
        } finally {
            logger.detachAppender(appender);
        }
    }
}