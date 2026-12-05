package cn.tolim.brainid.communal.data.eventsourcing;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service("domainEventStore")
public class DomainEventStore {

    public static final int MAX_READ_LIMIT = 1000;

    private final DomainEventRepository repository;
    private final AggregateSnapshotRepository snapshots;
    private final SnapshotPolicy snapshotPolicy;
    private final Clock clock;

    public DomainEventStore(DomainEventRepository repository,
                            AggregateSnapshotRepository snapshots,
                            SnapshotPolicy snapshotPolicy,
                            Clock clock) {
        this.repository = repository;
        this.snapshots = snapshots;
        this.snapshotPolicy = snapshotPolicy;
        this.clock = clock;
    }

    // Runs in the caller's transaction so the command, its events and its read model commit together.
    public List<DomainEvent> append(String instId, String aggregateType, String aggregateId,
                                    long expectedVersion, List<EventDraft> drafts, Actor actor) {
        requireIdentity(instId, aggregateType, aggregateId);
        if (expectedVersion < 0) {
            throw new ValidationException("EVENT_APPEND_INVALID",
                    "Expected version must not be negative: " + expectedVersion);
        }
        if (drafts.isEmpty()) {
            throw new ValidationException("EVENT_APPEND_INVALID",
                    "Append requires at least one event draft for " + aggregateType + '/'
                            + aggregateId);
        }
        long currentVersion = repository.currentVersion(aggregateType, aggregateId);
        if (currentVersion != expectedVersion) {
            throw versionConflict(aggregateType, aggregateId, expectedVersion, currentVersion);
        }
        // Truncating to milliseconds keeps the returned instant equal to the stored timestamp.
        Instant occurredDate = clock.instant().truncatedTo(ChronoUnit.MILLIS);
        List<DomainEvent> appended = new ArrayList<>(drafts.size());
        long version = currentVersion;
        for (EventDraft draft : drafts) {
            version++;
            DomainEvent pending = new DomainEvent(UUID.randomUUID().toString(), 0L, instId,
                    aggregateType, aggregateId, version, draft.eventType(), draft.payloadJson(),
                    draft.metadataJson(), actor.id(), actor.name(), occurredDate);
            appended.add(pending.withSeq(repository.insert(pending)));
            if (snapshotPolicy.isDue(version)) {
                snapshots.save(aggregateType, aggregateId, version, draft.payloadJson());
            }
        }
        return List.copyOf(appended);
    }

    public List<DomainEvent> load(String aggregateType, String aggregateId) {
        return repository.load(aggregateType, aggregateId);
    }

    public List<DomainEvent> readAfter(String instId, long afterSeq, int limit) {
        if (instId == null || instId.isBlank()) {
            throw new ValidationException("EVENT_READ_LIMIT_INVALID",
                    "A tenant-scoped read requires an instId");
        }
        requireReadWindow(afterSeq, limit);
        return repository.readAfter(instId, afterSeq, limit);
    }

    public List<DomainEvent> readAggregate(String aggregateType, String aggregateId,
                                           long afterVersion) {
        if (afterVersion < 0) {
            throw new ValidationException("EVENT_READ_LIMIT_INVALID",
                    "afterVersion must not be negative: " + afterVersion);
        }
        return repository.readAggregate(aggregateType, aggregateId, afterVersion);
    }

    public long currentVersion(String aggregateType, String aggregateId) {
        return repository.currentVersion(aggregateType, aggregateId);
    }

    public List<DomainEvent> page(String instId, String aggregateType, String aggregateId,
                                  String eventType, int limit, long offset) {
        requireReadWindow(offset, limit);
        return repository.page(instId, aggregateType, aggregateId, eventType, limit, offset);
    }

    public long count(String instId, String aggregateType, String aggregateId, String eventType) {
        return repository.count(instId, aggregateType, aggregateId, eventType);
    }

    private static void requireIdentity(String instId, String aggregateType, String aggregateId) {
        if (instId == null || instId.isBlank()) {
            throw new ValidationException("EVENT_APPEND_INVALID", "Append requires an instId");
        }
        if (aggregateType == null || aggregateType.isBlank()) {
            throw new ValidationException("EVENT_APPEND_INVALID", "Append requires an aggregateType");
        }
        if (aggregateId == null || aggregateId.isBlank()) {
            throw new ValidationException("EVENT_APPEND_INVALID",
                    "Append requires an aggregateId for aggregate type " + aggregateType);
        }
    }

    private static void requireReadWindow(long after, int limit) {
        if (after < 0) {
            throw new ValidationException("EVENT_READ_LIMIT_INVALID",
                    "Read offset must not be negative: " + after);
        }
        if (limit < 1 || limit > MAX_READ_LIMIT) {
            throw new ValidationException("EVENT_READ_LIMIT_INVALID",
                    "Read limit must be between 1 and " + MAX_READ_LIMIT + ": " + limit);
        }
    }

    private static ConflictException versionConflict(String aggregateType, String aggregateId,
                                                     long expectedVersion, long currentVersion) {
        return new ConflictException("EVENT_VERSION_CONFLICT",
                "Aggregate " + aggregateType + '/' + aggregateId + " is at version "
                        + currentVersion + ", append expected version " + expectedVersion);
    }
}