package cn.tolim.brainid.mgpt.event;

import java.time.Instant;
import java.util.List;

public final class EventViews {

    private EventViews() {
    }

    public record EventView(
            String id,
            String instId,
            String orgId,
            String actorId,
            String actorName,
            String eventType,
            String aggregate,
            String aggregateId,
            String payload,
            String previousHash,
            String hash,
            Instant occurredDate) {
    }

    public record DeliveryView(
            String id,
            String subscriptionId,
            String eventId,
            String status,
            int attempts,
            String lastError,
            Instant nextAttempt,
            Instant createdDate,
            Instant deliveredDate) {
    }

    public record ReplayRequest(
            List<String> eventIds,
            Instant from,
            Instant to,
            String eventType) {
    }

    public record ReplayResult(int enqueued) {
    }

    public record VerifyResult(
            boolean valid,
            long checked,
            String firstBrokenId,
            Long firstBrokenSeq,
            String expectedHash,
            String actualHash,
            String expectedPreviousHash,
            String actualPreviousHash) {
    }

    public record Page<T>(int page, int size, long total, List<T> rows) {
    }
}