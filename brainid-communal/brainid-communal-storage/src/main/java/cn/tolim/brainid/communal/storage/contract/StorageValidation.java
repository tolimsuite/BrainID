package cn.tolim.brainid.communal.storage.contract;

import java.time.Duration;

public final class StorageValidation {

    private StorageValidation() {
    }

    public static void requireLocation(String bucket, String key) {
        if (bucket == null || bucket.isBlank()) {
            throw new IllegalArgumentException("bucket must not be blank");
        }
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("key must not be blank");
        }
    }

    public static void requireExpiry(Duration expiry) {
        if (expiry == null) {
            throw new IllegalArgumentException("expiry must not be null");
        }
        if (expiry.isZero() || expiry.isNegative()) {
            throw new IllegalArgumentException("expiry must be positive: " + expiry);
        }
    }

    public static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
