package cn.tolim.brainid.communal.core.id.uuid;


public class TimestampUUIDGenerator
        extends UnsynchronizedTimestampUUIDGenerator
        implements UuidGenerator {
    public TimestampUUIDGenerator(int clock_sequence,
                                  byte[] node) {
        super(clock_sequence, node);
    }

    @Override
    public UUID nextUUID() {
        synchronized (this) {
            checkSystemTime();
            return super.nextUUID();
        }
    }

}
