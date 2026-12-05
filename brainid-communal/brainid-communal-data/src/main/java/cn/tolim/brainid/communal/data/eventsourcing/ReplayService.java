package cn.tolim.brainid.communal.data.eventsourcing;

import cn.tolim.brainid.communal.core.error.ValidationException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class ReplayService {

    public static final int MAX_REPLAY_EVENTS = 1000;

    private final ProjectionRegistry registry;
    private final DomainEventRepository repository;
    private final ProjectionCheckpointRepository checkpoints;

    public ReplayService(ProjectionRegistry registry,
                         DomainEventRepository repository,
                         ProjectionCheckpointRepository checkpoints) {
        this.registry = registry;
        this.repository = repository;
        this.checkpoints = checkpoints;
    }

    public record ProjectionStatus(String name, long position, long lag) {
    }

    public record ReplayOutcome(String projector, long fromPosition, boolean dryRun, long applied,
                                long position) {
    }

    public List<ProjectionStatus> projections(String instId) {
        requireTenant(instId);
        long latest = repository.maxSeq(instId);
        List<ProjectionStatus> statuses = new ArrayList<>();
        for (Projection projection : registry.all()) {
            long position = checkpoints.position(projection.name(), instId);
            statuses.add(new ProjectionStatus(projection.name(), position,
                    Math.max(0L, latest - position)));
        }
        return List.copyOf(statuses);
    }

    public ReplayOutcome replay(String instId, String projectorName, long fromPosition,
                                boolean dryRun, int maxEvents) {
        requireTenant(instId);
        Projection projection = registry.require(projectorName);
        if (fromPosition < 0) {
            throw new ValidationException("PROJECTION_REPLAY_INVALID",
                    "fromPosition must not be negative: " + fromPosition);
        }
        if (maxEvents < 1 || maxEvents > MAX_REPLAY_EVENTS) {
            throw new ValidationException("PROJECTION_REPLAY_INVALID",
                    "maxEvents must be between 1 and " + MAX_REPLAY_EVENTS + ": " + maxEvents);
        }
        List<DomainEvent> events = repository.readAfter(instId, fromPosition, maxEvents);
        long applied = 0;
        long consumed = fromPosition;
        for (DomainEvent event : events) {
            consumed = event.seq();
            if (!projection.supports(event.aggregateType())) {
                continue;
            }
            if (!dryRun) {
                projection.apply(event);
            }
            applied++;
        }
        if (!dryRun && consumed > fromPosition) {
            checkpoints.save(projection.name(), instId, consumed);
        }
        long position = dryRun ? checkpoints.position(projection.name(), instId) : consumed;
        return new ReplayOutcome(projection.name(), fromPosition, dryRun, applied, position);
    }

    public long replayAggregate(String projectorName, String aggregateType, String aggregateId) {
        return replayAggregate(projectorName, aggregateType, aggregateId, false);
    }

    public long replayAggregate(String projectorName, String aggregateType, String aggregateId,
                                boolean dryRun) {
        Projection projection = registry.require(projectorName);
        List<DomainEvent> events = repository.readAggregate(aggregateType, aggregateId, 0L);
        long applied = 0;
        for (DomainEvent event : events) {
            if (!projection.supports(event.aggregateType())) {
                continue;
            }
            if (!dryRun) {
                projection.apply(event);
            }
            applied++;
        }
        // A per-aggregate repair must not move the checkpoint of the tenant-ordered replay.
        return applied;
    }

    private static void requireTenant(String instId) {
        if (instId == null || instId.isBlank()) {
            throw new ValidationException("PROJECTION_REPLAY_INVALID",
                    "Projection administration requires a tenant instId");
        }
    }
}