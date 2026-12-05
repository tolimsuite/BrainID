package cn.tolim.brainid.communal.data.event;

import java.time.Instant;
import java.util.List;

public interface EventRepository {

    // The hash covers the row sequence, so the value must be reserved before the row is inserted.
    long nextSeq();

    // Serializes chain appends per institution until the surrounding transaction ends.
    void lockChain(String instId);

    String latestHash(String instId);

    void insert(EventRecord event);

    EventRecord findById(String instId, String id);

    List<EventRecord> range(String instId, String eventType, Instant from, Instant to, int limit);

    List<EventRecord> page(String instId, String eventType, String aggregate, Instant from,
                           Instant to, int limit, int offset);

    long count(String instId, String eventType, String aggregate, Instant from, Instant to);

    List<EventRecord> chain(String instId);
}