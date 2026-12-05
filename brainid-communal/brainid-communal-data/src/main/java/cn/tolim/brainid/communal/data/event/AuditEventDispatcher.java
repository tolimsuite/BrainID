package cn.tolim.brainid.communal.data.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

public class AuditEventDispatcher implements AutoCloseable {

    private static final Logger LOGGER = LoggerFactory.getLogger(AuditEventDispatcher.class);

    private final AuditEventPublisher publisher;
    private final ThreadPoolExecutor executor;
    private final AtomicLong published = new AtomicLong();
    private final AtomicLong failed = new AtomicLong();
    private final AtomicLong dropped = new AtomicLong();

    public AuditEventDispatcher(AuditEventPublisher publisher, int workers, int queueCapacity) {
        if (workers < 1 || queueCapacity < 1) {
            throw new IllegalArgumentException(
                    "Audit dispatcher needs positive workers and capacity; got "
                            + workers + " and " + queueCapacity);
        }
        this.publisher = publisher;
        this.executor = new ThreadPoolExecutor(workers, workers, 0L, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(queueCapacity), runnable -> {
            Thread thread = new Thread(runnable, "brainid-audit-event");
            thread.setDaemon(true);
            return thread;
        });
    }

    public void publish(String instId, String orgId, String actorId, String actorName,
                        String eventType, String aggregate, String aggregateId,
                        Map<String, Object> payload) {
        try {
            executor.execute(() -> write(instId, orgId, actorId, actorName, eventType, aggregate,
                    aggregateId, payload));
        } catch (RejectedExecutionException exception) {
            // A full queue drops the event, so the loss is counted and logged instead of ignored.
            dropped.incrementAndGet();
            LOGGER.error("Audit event dropped because the dispatcher queue is full, instId={},"
                    + " eventType={}, aggregateId={}", instId, eventType, aggregateId);
        }
    }

    public long published() {
        return published.get();
    }

    public long failed() {
        return failed.get();
    }

    public long dropped() {
        return dropped.get();
    }

    int queueSize() {
        return executor.getQueue().size();
    }

    @Override
    public void close() {
        executor.shutdown();
    }

    private void write(String instId, String orgId, String actorId, String actorName,
                       String eventType, String aggregate, String aggregateId,
                       Map<String, Object> payload) {
        try {
            publisher.publish(instId, orgId, actorId, actorName, eventType, aggregate, aggregateId,
                    payload);
            published.incrementAndGet();
        } catch (RuntimeException exception) {
            // The request has already completed, so the worker is the only place that can report.
            failed.incrementAndGet();
            LOGGER.error("Audit event could not be stored, instId={}, eventType={}, aggregateId={}",
                    instId, eventType, aggregateId, exception);
        }
    }
}