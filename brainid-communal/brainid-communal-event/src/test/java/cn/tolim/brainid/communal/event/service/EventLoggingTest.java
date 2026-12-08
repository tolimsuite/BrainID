package cn.tolim.brainid.communal.event.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import cn.tolim.brainid.communal.event.EventPostgresTestSupport;
import cn.tolim.brainid.communal.event.domain.OutboxEvent;
import cn.tolim.brainid.communal.event.domain.WebhookSubscription;
import cn.tolim.brainid.communal.event.transport.FakeWebhookTransport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

class EventLoggingTest extends EventPostgresTestSupport {

    private static final String URL_MARKER = "https://hooks.example.com/private-path";
    private static final String PAYLOAD_MARKER = "payload-marker-value";

    private final List<Logger> loggers = List.of(
            (Logger) LoggerFactory.getLogger(WebhookDispatcher.class),
            (Logger) LoggerFactory.getLogger(EventPublisher.class),
            (Logger) LoggerFactory.getLogger(WebhookSubscriptionService.class));
    private final List<Level> previousLevels = new ArrayList<>();
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();

    @BeforeEach
    void attachAppender() {
        previousLevels.clear();
        appender.start();
        for (Logger logger : loggers) {
            previousLevels.add(logger.getLevel());
            logger.setLevel(Level.DEBUG);
            logger.addAppender(appender);
        }
    }

    @AfterEach
    void detachAppender() {
        appender.stop();
        for (int i = 0; i < loggers.size(); i++) {
            loggers.get(i).detachAppender(appender);
            loggers.get(i).setLevel(previousLevels.get(i));
        }
    }

    @Test
    void emitsNoUrlPayloadOrSecretKeyWhileRegisteringAndDispatching() {
        WebhookSubscription subscription = subscriptionService().register(URL_MARKER, List.of("account.created"));
        OutboxEvent event =
                eventPublisher().append("account.created", "account", "42", Map.of("marker", PAYLOAD_MARKER));
        FakeWebhookTransport transport = new FakeWebhookTransport();
        transport.enqueueFailure("connection refused");

        dispatcher(transport).dispatchDue(clock.instant(), 3);

        assertThat(event.id()).isPositive();
        String secretKeyId = subscription.secretKeyId();
        assertThat(appender.list).isNotEmpty();
        assertThat(appender.list)
                .extracting(ILoggingEvent::getFormattedMessage)
                .anyMatch(message -> message.contains("webhook dispatch pass completed"))
                .allSatisfy(message -> assertThat(message)
                        .doesNotContain(URL_MARKER)
                        .doesNotContain("hooks.example.com")
                        .doesNotContain(PAYLOAD_MARKER)
                        .doesNotContain(secretKeyId));
    }
}