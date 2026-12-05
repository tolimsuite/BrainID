package cn.tolim.brainid.communal.data.eventsourcing;

import cn.tolim.brainid.communal.core.error.ConflictException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class FakeDomainEventRepository implements DomainEventRepository {

    private static final Instant STORED_AT = Instant.parse("2026-02-01T10:00:00Z");

    private final List<DomainEvent> events = new ArrayList<>();

    private long nextSeq = 1L;
    private boolean rejectNextInsert;

    void rejectNextInsert() {
        rejectNextInsert = true;
    }

    DomainEvent store(String instId, String aggregateType, String aggregateId, long version,
                      String eventType) {
        DomainEvent event = new DomainEvent("event-" + nextSeq, nextSeq, instId, aggregateType,
                aggregateId, version, eventType, "{}", null, "admin-1", "Admin", STORED_AT);
        nextSeq++;
        events.add(event);
        return event;
    }

    @Override
    public long currentVersion(String aggregateType, String aggregateId) {
        return events.stream()
                .filter(event -> event.aggregateType().equals(aggregateType))
                .filter(event -> event.aggregateId().equals(aggregateId))
                .mapToLong(DomainEvent::aggregateVersion)
                .max()
                .orElse(0L);
    }

    @Override
    public List<DomainEvent> load(String aggregateType, String aggregateId) {
        return events.stream()
                .filter(event -> event.aggregateType().equals(aggregateType))
                .filter(event -> event.aggregateId().equals(aggregateId))
                .sorted(Comparator.comparingLong(DomainEvent::aggregateVersion))
                .toList();
    }

    @Override
    public List<DomainEvent> readAfter(String instId, long afterSeq, int limit) {
        return events.stream()
                .filter(event -> event.instId().equals(instId))
                .filter(event -> event.seq() > afterSeq)
                .sorted(Comparator.comparingLong(DomainEvent::seq))
                .limit(limit)
                .toList();
    }

    @Override
    public List<DomainEvent> readAggregate(String aggregateType, String aggregateId,
                                           long afterVersion) {
        return events.stream()
                .filter(event -> event.aggregateType().equals(aggregateType))
                .filter(event -> event.aggregateId().equals(aggregateId))
                .filter(event -> event.aggregateVersion() > afterVersion)
                .sorted(Comparator.comparingLong(DomainEvent::aggregateVersion))
                .toList();
    }

    @Override
    public long maxSeq(String instId) {
        return events.stream()
                .filter(event -> event.instId().equals(instId))
                .mapToLong(DomainEvent::seq)
                .max()
                .orElse(0L);
    }

    @Override
    public long insert(DomainEvent event) {
        if (rejectNextInsert) {
            rejectNextInsert = false;
            throw new ConflictException("EVENT_VERSION_CONFLICT",
                    "Aggregate already has version " + event.aggregateVersion());
        }
        boolean duplicate = events.stream()
                .anyMatch(stored -> stored.aggregateType().equals(event.aggregateType())
                        && stored.aggregateId().equals(event.aggregateId())
                        && stored.aggregateVersion() == event.aggregateVersion());
        if (duplicate) {
            throw new ConflictException("EVENT_VERSION_CONFLICT",
                    "Aggregate already has version " + event.aggregateVersion());
        }
        long seq = nextSeq++;
        events.add(event.withSeq(seq));
        return seq;
    }

    @Override
    public List<DomainEvent> page(String instId, String aggregateType, String aggregateId,
                                  String eventType, int limit, long offset) {
        return events.stream()
                .filter(event -> event.instId().equals(instId))
                .filter(event -> aggregateType == null || event.aggregateType().equals(aggregateType))
                .filter(event -> aggregateId == null || event.aggregateId().equals(aggregateId))
                .filter(event -> eventType == null || event.eventType().equals(eventType))
                .sorted(Comparator.comparingLong(DomainEvent::seq).reversed())
                .skip(offset)
                .limit(limit)
                .toList();
    }

    @Override
    public long count(String instId, String aggregateType, String aggregateId, String eventType) {
        return events.stream()
                .filter(event -> event.instId().equals(instId))
                .filter(event -> aggregateType == null || event.aggregateType().equals(aggregateType))
                .filter(event -> aggregateId == null || event.aggregateId().equals(aggregateId))
                .filter(event -> eventType == null || event.eventType().equals(eventType))
                .count();
    }
}