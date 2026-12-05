package cn.tolim.brainid.communal.data.risk;

import java.time.Instant;
import java.util.Locale;

public final class FixedWindow {

    private static final String RATE_KEY_PREFIX = "brainid:rate:";

    private FixedWindow() {
    }

    public static long windowIndex(Instant now, int windowSeconds) {
        requirePositiveWindow(windowSeconds);
        return now.getEpochSecond() / windowSeconds;
    }

    // The institution is part of the key so one tenant cannot consume another tenant's budget.
    public static String key(String scope, String instId, String identity, long windowIndex) {
        return RATE_KEY_PREFIX + scope.toLowerCase(Locale.ROOT) + ':' + instId + ':' + identity
                + ':' + windowIndex;
    }

    public static int retryAfterSeconds(Instant now, int windowSeconds) {
        long windowIndex = windowIndex(now, windowSeconds);
        long windowEnd = (windowIndex + 1) * windowSeconds;
        long remaining = windowEnd - now.getEpochSecond();
        return (int) Math.max(remaining, 1L);
    }

    private static void requirePositiveWindow(int windowSeconds) {
        if (windowSeconds <= 0) {
            throw new IllegalArgumentException(
                    "windowSeconds must be positive but was " + windowSeconds);
        }
    }
}