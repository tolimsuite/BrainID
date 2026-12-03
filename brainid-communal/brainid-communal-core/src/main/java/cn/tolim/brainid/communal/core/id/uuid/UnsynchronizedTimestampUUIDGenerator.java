package cn.tolim.brainid.communal.core.id.uuid;


public class UnsynchronizedTimestampUUIDGenerator implements UuidGenerator {
    public static final long EPOCH_OFFSET = 12219292800000L;

    public static final long CLOCK_RES = 10000L;

    protected long last_time;
    protected long clock_adj;
    protected int clock_sequence;
    protected byte[] node;

    public UnsynchronizedTimestampUUIDGenerator(int clock_sequence,
                                                byte[] node) {
        if (clock_sequence < 0 || clock_sequence >= 16384) {
            throw new IllegalArgumentException();
        }
        if (node == null) {
            throw new NullPointerException();
        }
        if (node.length != 6) {
            throw new IllegalArgumentException();
        }
        this.clock_sequence = clock_sequence;
        this.node = (byte[]) node.clone();
        checkSystemTime();
    }

    protected void checkSystemTime() {
        long sys_time = System.currentTimeMillis();

        if (sys_time < last_time) {
            clock_sequence = UUIDRandomness.nextRandomClockSequence(clock_sequence);
        }

        if (sys_time != last_time) {
            last_time = sys_time;
            clock_adj = 0;
        }
    }

    protected void adjustmentOverflow() throws IllegalStateException {
        checkSystemTime();
        if (clock_adj >= CLOCK_RES) {
            throw new IllegalStateException();
        }
    }

    @Override
    public UUID nextUUID() {
        long unique_time = (last_time + EPOCH_OFFSET) * CLOCK_RES + clock_adj;
        if (++clock_adj > CLOCK_RES) {
            adjustmentOverflow();
        }

        return new UUID((int) (unique_time & 0xFFFFFFFF),
                (short) ((unique_time >> 32) & 0xFFFF),
                (short) (((unique_time >> 48) & 0x0FFF) | UUID.VERSION_TIMESTAMP),
                (byte) (clock_sequence & 0xFF),
                (byte) (((clock_sequence >> 8) & 0x3F) | UUID.VARIANT_DCE),
                node);
    }
}
