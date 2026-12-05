package cn.tolim.brainid.mgpt.eventsourcing;

import cn.tolim.brainid.communal.data.eventsourcing.ReplayService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;
import java.util.List;

public final class EventsourcingViews {

    private EventsourcingViews() {
    }

    public record EventView(
            String id,
            long seq,
            String instId,
            String aggregateType,
            String aggregateId,
            long aggregateVersion,
            String eventType,
            String payload,
            String metadata,
            String actorId,
            String actorName,
            Instant occurredDate) {
    }

    public record Page<T>(int page, int size, long total, List<T> rows) {
    }

    public record AggregateHistory(
            String aggregateType,
            String aggregateId,
            long version,
            List<EventView> events) {
    }

    public record AggregateState(
            String aggregateType,
            String aggregateId,
            long version,
            Long snapshotVersion,
            String snapshotState,
            Instant snapshotDate) {
    }

    public record ProjectionStatus(String name, long position, long lag) {
    }

    public record ProjectionSummary(List<ProjectionStatus> projections) {
    }

    public record ReplayRequest(
            @Min(0) Long fromPosition,
            Boolean dryRun,
            @Min(1) @Max(ReplayService.MAX_REPLAY_EVENTS) Integer maxEvents,
            String instId) {
    }

    public record ReplayResult(
            String projector,
            long fromPosition,
            long applied,
            long position,
            boolean dryRun) {
    }

    public record RebuildRequest(
            @NotBlank String projector,
            Boolean dryRun) {
    }

    public record RebuildResult(
            String projector,
            String aggregateType,
            String aggregateId,
            long applied,
            boolean dryRun) {
    }

    public record BootstrapResult(
            int users,
            int organizations,
            int groups,
            int policies) {
    }
}