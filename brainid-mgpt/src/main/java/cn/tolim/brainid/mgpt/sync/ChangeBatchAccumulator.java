package cn.tolim.brainid.mgpt.sync;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class ChangeBatchAccumulator {

    private final long debounceNanos;

    private final Map<String, ChangeNotification> pending = new LinkedHashMap<>();

    private long lastReceivedNanos;

    private boolean received;

    ChangeBatchAccumulator(Duration debounce) {
        this.debounceNanos = debounce.toNanos();
    }

    synchronized void add(ChangeNotification notification, long nowNanos) {
        pending.putIfAbsent(notification.key(), notification);
        lastReceivedNanos = nowNanos;
        received = true;
    }

    synchronized List<ChangeNotification> drainIfDue(long nowNanos) {
        if (!received || nowNanos - lastReceivedNanos < debounceNanos) {
            return List.of();
        }
        List<ChangeNotification> batch = List.copyOf(pending.values());
        pending.clear();
        received = false;
        return batch;
    }

    synchronized long millisUntilDue(long nowNanos) {
        if (!received) {
            return Long.MAX_VALUE;
        }
        long remaining = debounceNanos - (nowNanos - lastReceivedNanos);
        return remaining <= 0 ? 0 : (remaining + 999_999L) / 1_000_000L;
    }
}