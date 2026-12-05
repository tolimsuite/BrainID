package cn.tolim.brainid.communal.data.event;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class AuditEventDispatcherTest {

    @Test
    void publishesTheQueuedEventOnTheWorkerThread() {
        RecordingPublisher publisher = new RecordingPublisher();
        AuditEventDispatcher dispatcher = new AuditEventDispatcher(publisher, 1, 10);
        try {
            dispatcher.publish("inst-1", null, "user-1", "alice", "API_CALL", "http",
                    "POST /apis/hook", Map.of("status", 200));

            assertThat(await(() -> publisher.size() == 1)).isTrue();
            assertThat(await(() -> dispatcher.published() == 1)).isTrue();
        } finally {
            dispatcher.close();
        }
    }

    @Test
    void countsAnEventThatCannotBeStored() {
        AuditEventDispatcher dispatcher = new AuditEventDispatcher(new FailingPublisher(), 1, 10);
        try {
            dispatcher.publish("inst-1", null, "user-1", "alice", "API_CALL", "http",
                    "POST /apis/hook", Map.of());

            assertThat(await(() -> dispatcher.failed() == 1)).isTrue();
            assertThat(dispatcher.published()).isZero();
        } finally {
            dispatcher.close();
        }
    }

    @Test
    void dropsAndCountsWhenTheQueueIsFull() throws InterruptedException {
        BlockingPublisher publisher = new BlockingPublisher();
        AuditEventDispatcher dispatcher = new AuditEventDispatcher(publisher, 1, 1);
        try {
            dispatcher.publish("inst-1", null, "user-1", "alice", "API_CALL", "http",
                    "one", Map.of());
            assertThat(publisher.started.await(2, TimeUnit.SECONDS)).isTrue();
            dispatcher.publish("inst-1", null, "user-1", "alice", "API_CALL", "http",
                    "two", Map.of());
            dispatcher.publish("inst-1", null, "user-1", "alice", "API_CALL", "http",
                    "three", Map.of());

            assertThat(dispatcher.dropped()).isEqualTo(1);
            assertThat(dispatcher.failed()).isZero();
        } finally {
            publisher.release.countDown();
            dispatcher.close();
        }
    }

    private static boolean await(BooleanSupplier condition) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
        while (System.nanoTime() < deadline) {
            if (condition.getAsBoolean()) {
                return true;
            }
            Thread.onSpinWait();
        }
        return condition.getAsBoolean();
    }

    private static final class RecordingPublisher extends AuditEventPublisher {

        private final List<Map<String, Object>> events = new ArrayList<>();

        private RecordingPublisher() {
            super(mock(EventStore.class), mock(WebhookSubscriptionRepository.class),
                    mock(Deliveries.class), false);
        }

        @Override
        public EventRecord publish(String instId, String orgId, String actorId, String actorName,
                                   String eventType, String aggregate, String aggregateId,
                                   Map<String, Object> payload) {
            synchronized (events) {
                events.add(payload);
            }
            return null;
        }

        private int size() {
            synchronized (events) {
                return events.size();
            }
        }
    }

    private static final class FailingPublisher extends AuditEventPublisher {

        private FailingPublisher() {
            super(mock(EventStore.class), mock(WebhookSubscriptionRepository.class),
                    mock(Deliveries.class), false);
        }

        @Override
        public EventRecord publish(String instId, String orgId, String actorId, String actorName,
                                   String eventType, String aggregate, String aggregateId,
                                   Map<String, Object> payload) {
            throw new IllegalStateException("the event store is unavailable");
        }
    }

    private static final class BlockingPublisher extends AuditEventPublisher {

        private final CountDownLatch started = new CountDownLatch(1);
        private final CountDownLatch release = new CountDownLatch(1);

        private BlockingPublisher() {
            super(mock(EventStore.class), mock(WebhookSubscriptionRepository.class),
                    mock(Deliveries.class), false);
        }

        @Override
        public EventRecord publish(String instId, String orgId, String actorId, String actorName,
                                   String eventType, String aggregate, String aggregateId,
                                   Map<String, Object> payload) {
            started.countDown();
            try {
                release.await(2, TimeUnit.SECONDS);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }
            return null;
        }
    }
}