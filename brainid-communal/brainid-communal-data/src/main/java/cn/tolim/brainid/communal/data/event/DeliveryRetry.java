package cn.tolim.brainid.communal.data.event;

import java.time.Instant;

public final class DeliveryRetry {

    public static final int MAX_ATTEMPTS = 8;

    private static final long BASE_DELAY_SECONDS = 30;

    private static final long MAX_DELAY_SECONDS = 3600;

    private DeliveryRetry() {
    }

    public record Outcome(DeliveryStatus status, int attempts, Instant nextAttempt) {
    }

    public static Outcome afterFailure(int attemptsBefore, Instant now) {
        int attempts = attemptsBefore + 1;
        if (attempts >= MAX_ATTEMPTS) {
            return new Outcome(DeliveryStatus.DEAD, attempts, null);
        }
        return new Outcome(DeliveryStatus.FAILED, attempts,
                now.plusSeconds(delaySeconds(attempts)));
    }

    public static long delaySeconds(int attempts) {
        return Math.min(MAX_DELAY_SECONDS, BASE_DELAY_SECONDS << attempts);
    }
}