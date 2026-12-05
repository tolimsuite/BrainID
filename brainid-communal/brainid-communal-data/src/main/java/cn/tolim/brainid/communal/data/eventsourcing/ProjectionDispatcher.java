package cn.tolim.brainid.communal.data.eventsourcing;

import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class ProjectionDispatcher {

    private final ProjectionRegistry registry;
    private final ProjectionCheckpointRepository checkpoints;
    private final ProjectionFailureRepository failures;

    public ProjectionDispatcher(ProjectionRegistry registry,
                                ProjectionCheckpointRepository checkpoints,
                                ProjectionFailureRepository failures) {
        this.registry = registry;
        this.checkpoints = checkpoints;
        this.failures = failures;
    }

    // Runs inside the append transaction so the read model is consistent when the command commits.
    public void applyInTransaction(List<DomainEvent> events) {
        for (Projection projection : registry.all()) {
            // No checkpoint read: a passed event must be applied even when a concurrent writer moved on.
            Map<String, Long> consumedByInst = new LinkedHashMap<>();
            for (DomainEvent event : events) {
                if (projection.supports(event.aggregateType())) {
                    try {
                        projection.apply(event);
                    } catch (RuntimeException exception) {
                        failures.record(projection.name(), event.id(), exception.toString());
                        throw exception;
                    }
                }
                consumedByInst.merge(event.instId(), event.seq(), Math::max);
            }
            for (Map.Entry<String, Long> consumed : consumedByInst.entrySet()) {
                checkpoints.save(projection.name(), consumed.getKey(), consumed.getValue());
            }
        }
    }
}