package cn.tolim.brainid.mgpt.sync;

final class CdcReconnect {

    static final long BASE_DELAY_MILLIS = 1_000L;

    static final long MAX_DELAY_MILLIS = 60_000L;

    private CdcReconnect() {
    }

    static long delayMillis(int failedAttempts) {
        if (failedAttempts < 1) {
            throw new IllegalArgumentException(
                    "failedAttempts must be positive but was " + failedAttempts);
        }
        int shift = Math.min(failedAttempts - 1, 6);
        return Math.min(MAX_DELAY_MILLIS, BASE_DELAY_MILLIS << shift);
    }

    static boolean shouldRetry(boolean running, int failedAttempts) {
        return running && failedAttempts >= 1;
    }
}