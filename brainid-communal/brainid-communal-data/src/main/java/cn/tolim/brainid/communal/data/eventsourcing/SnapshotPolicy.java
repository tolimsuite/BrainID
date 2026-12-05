package cn.tolim.brainid.communal.data.eventsourcing;

import cn.tolim.brainid.communal.core.error.ValidationException;

public record SnapshotPolicy(int everyEvents) {

    public static final int DEFAULT_EVERY_EVENTS = 50;

    public SnapshotPolicy {
        if (everyEvents < 1) {
            throw new ValidationException("SNAPSHOT_POLICY_INVALID",
                    "Snapshot interval must be at least 1: " + everyEvents);
        }
    }

    public static SnapshotPolicy defaults() {
        return new SnapshotPolicy(DEFAULT_EVERY_EVENTS);
    }

    public boolean isDue(long version) {
        return version > 0 && version % everyEvents == 0;
    }
}