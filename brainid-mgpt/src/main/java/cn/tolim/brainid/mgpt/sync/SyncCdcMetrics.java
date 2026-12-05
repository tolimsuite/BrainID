package cn.tolim.brainid.mgpt.sync;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class SyncCdcMetrics {

    private final AtomicLong received = new AtomicLong();

    private final AtomicLong batches = new AtomicLong();

    private final AtomicLong pushes = new AtomicLong();

    private final AtomicLong failures = new AtomicLong();

    private final AtomicLong disconnects = new AtomicLong();

    private volatile Instant lastEventAt;

    public void notificationReceived(Instant receivedAt) {
        received.incrementAndGet();
        lastEventAt = receivedAt;
    }

    public void batchProcessed() {
        batches.incrementAndGet();
    }

    public void pushCompleted() {
        pushes.incrementAndGet();
    }

    public void failureRecorded() {
        failures.incrementAndGet();
    }

    public void listenerDisconnected() {
        disconnects.incrementAndGet();
    }

    long received() {
        return received.get();
    }

    long batches() {
        return batches.get();
    }

    long pushes() {
        return pushes.get();
    }

    long failures() {
        return failures.get();
    }

    long disconnects() {
        return disconnects.get();
    }

    Instant lastEventAt() {
        return lastEventAt;
    }
}