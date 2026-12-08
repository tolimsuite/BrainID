package cn.tolim.brainid.communal.core.id;

import java.util.function.LongSupplier;

public final class SnowflakeIdGenerator {

    // fixed epoch keeps the 41-bit timeline valid until 2093
    public static final long DEFAULT_EPOCH_MILLIS = 1704067200000L;

    private static final int NODE_BITS = 10;
    private static final int SEQUENCE_BITS = 12;
    private static final long MAX_NODE_ID = (1L << NODE_BITS) - 1;
    private static final long SEQUENCE_MASK = (1L << SEQUENCE_BITS) - 1;
    private static final int TIMESTAMP_SHIFT = NODE_BITS + SEQUENCE_BITS;

    private final long nodeId;
    private final long epochMillis;
    private final LongSupplier clock;
    private long lastTimestamp = -1L;
    private long sequence;

    public SnowflakeIdGenerator(long nodeId) {
        this(nodeId, DEFAULT_EPOCH_MILLIS, System::currentTimeMillis);
    }

    SnowflakeIdGenerator(long nodeId, long epochMillis, LongSupplier clock) {
        if (nodeId < 0 || nodeId > MAX_NODE_ID) {
            throw new IllegalArgumentException("nodeId must be between 0 and " + MAX_NODE_ID);
        }
        if (epochMillis < 0) {
            throw new IllegalArgumentException("epochMillis must not be negative: " + epochMillis);
        }
        this.nodeId = nodeId;
        this.epochMillis = epochMillis;
        this.clock = clock;
    }

    public synchronized long nextId() {
        long timestamp = clock.getAsLong();
        if (timestamp < epochMillis) {
            throw new IllegalStateException("clock is before the epoch");
        }
        if (timestamp < lastTimestamp) {
            throw new IllegalStateException("clock moved backwards by " + (lastTimestamp - timestamp) + " ms");
        }
        if (timestamp == lastTimestamp) {
            sequence = (sequence + 1) & SEQUENCE_MASK;
            if (sequence == 0) {
                timestamp = waitNextMillis(lastTimestamp);
            }
        } else {
            sequence = 0;
        }
        lastTimestamp = timestamp;
        return ((timestamp - epochMillis) << TIMESTAMP_SHIFT) | (nodeId << SEQUENCE_BITS) | sequence;
    }

    private long waitNextMillis(long lastTimestamp) {
        long timestamp = clock.getAsLong();
        while (timestamp <= lastTimestamp) {
            Thread.onSpinWait();
            timestamp = clock.getAsLong();
        }
        return timestamp;
    }
}