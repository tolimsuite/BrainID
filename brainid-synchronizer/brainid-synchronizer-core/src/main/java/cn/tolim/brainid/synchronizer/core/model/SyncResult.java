package cn.tolim.brainid.synchronizer.core.model;

import java.util.List;

public record SyncResult(int scanned, int provisioned, int skipped, List<SyncFailure> failures) {

    public SyncResult {
        if (scanned < 0) {
            throw new IllegalArgumentException("scanned must not be negative");
        }
        if (provisioned < 0) {
            throw new IllegalArgumentException("provisioned must not be negative");
        }
        if (skipped < 0) {
            throw new IllegalArgumentException("skipped must not be negative");
        }
        if (failures == null) {
            throw new IllegalArgumentException("failures must not be null");
        }
        failures = List.copyOf(failures);
        if (scanned != provisioned + skipped + failures.size()) {
            throw new IllegalArgumentException(
                    "scanned must equal provisioned + skipped + failures but was " + scanned);
        }
    }

    public SyncResult(int scanned, int provisioned, int skipped) {
        this(scanned, provisioned, skipped, List.of());
    }

    public int failed() {
        return failures.size();
    }
}