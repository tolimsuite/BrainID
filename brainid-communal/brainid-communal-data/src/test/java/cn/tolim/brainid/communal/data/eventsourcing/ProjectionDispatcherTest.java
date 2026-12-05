package cn.tolim.brainid.communal.data.eventsourcing;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProjectionDispatcherTest {

    private static final Instant OCCURRED_AT = Instant.parse("2026-02-01T10:00:00Z");

    private final FakeProjectionCheckpointRepository checkpoints =
            new FakeProjectionCheckpointRepository();
    private final FakeProjectionFailureRepository failures =
            new FakeProjectionFailureRepository();

    @Test
    void appliesPassedEventsAndAdvancesTheCheckpoint() {
        RecordingProjection projection = new RecordingProjection("user-view");

        dispatcher(projection).applyInTransaction(List.of(event(1L), event(2L), event(3L),
                event(4L)));

        assertThat(projection.appliedSeqs()).containsExactly(1L, 2L, 3L, 4L);
        assertThat(checkpoints.position("user-view", "inst-1")).isEqualTo(4L);
    }

    @Test
    void appliesEventsEvenWhenTheCheckpointAlreadyPassedThem() {
        checkpoints.save("user-view", "inst-1", 5L);
        RecordingProjection projection = new RecordingProjection("user-view");

        dispatcher(projection).applyInTransaction(List.of(event(3L), event(4L)));

        assertThat(projection.appliedSeqs()).containsExactly(3L, 4L);
        assertThat(checkpoints.position("user-view", "inst-1")).isEqualTo(5L);
    }

    @Test
    void concurrentDispatchersApplyEveryPassedEventAndKeepTheHighestCheckpoint()
            throws Exception {
        List<Long> applied = Collections.synchronizedList(new ArrayList<>());
        Projection projection = new SeqRecordingProjection("user-view", applied);
        ProjectionDispatcher dispatcher = dispatcher(projection);
        CyclicBarrier start = new CyclicBarrier(2);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Void> first = executor.submit(dispatch(dispatcher, start,
                    List.of(event(1L), event(2L), event(3L))));
            Future<Void> second = executor.submit(dispatch(dispatcher, start,
                    List.of(event(3L), event(4L), event(5L))));

            first.get(5, TimeUnit.SECONDS);
            second.get(5, TimeUnit.SECONDS);
        } finally {
            executor.shutdownNow();
        }

        assertThat(applied).containsExactlyInAnyOrder(1L, 2L, 3L, 3L, 4L, 5L);
        assertThat(checkpoints.position("user-view", "inst-1")).isEqualTo(5L);
    }

    @Test
    void advancesCheckpointPastUnsupportedAggregateTypes() {
        RecordingProjection projection = new RecordingProjection("user-view", Set.of("User"));

        dispatcher(projection).applyInTransaction(List.of(event(1L, "User"), event(2L, "Group")));

        assertThat(projection.appliedSeqs()).containsExactly(1L);
        assertThat(checkpoints.position("user-view", "inst-1")).isEqualTo(2L);
    }

    @Test
    void keepsIndependentCheckpointsPerProjection() {
        checkpoints.save("audit-view", "inst-1", 1L);
        RecordingProjection first = new RecordingProjection("user-view");
        RecordingProjection second = new RecordingProjection("audit-view");

        dispatcher(first, second).applyInTransaction(List.of(event(1L), event(2L), event(3L)));

        assertThat(first.appliedSeqs()).containsExactly(1L, 2L, 3L);
        assertThat(second.appliedSeqs()).containsExactly(1L, 2L, 3L);
        assertThat(checkpoints.position("user-view", "inst-1")).isEqualTo(3L);
        assertThat(checkpoints.position("audit-view", "inst-1")).isEqualTo(3L);
    }

    @Test
    void keepsIndependentCheckpointsPerTenant() {
        RecordingProjection projection = new RecordingProjection("user-view");

        dispatcher(projection).applyInTransaction(List.of(
                event(1L, "inst-1", "User"), event(2L, "inst-2", "User"),
                event(3L, "inst-1", "User")));

        assertThat(projection.appliedSeqs()).containsExactly(1L, 2L, 3L);
        assertThat(checkpoints.position("user-view", "inst-1")).isEqualTo(3L);
        assertThat(checkpoints.position("user-view", "inst-2")).isEqualTo(2L);
    }

    @Test
    void recordsFailureAndKeepsCheckpointWhenAProjectionThrows() {
        checkpoints.save("user-view", "inst-1", 1L);
        RecordingProjection projection = new RecordingProjection("user-view");
        projection.failAtSeq(3L);

        assertThatThrownBy(() -> dispatcher(projection)
                .applyInTransaction(List.of(event(2L), event(3L), event(4L))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("sequence 3");

        assertThat(failures.recorded()).singleElement().satisfies(failure -> {
            assertThat(failure.projector()).isEqualTo("user-view");
            assertThat(failure.eventId()).isEqualTo("event-3");
            assertThat(failure.error()).contains("sequence 3");
        });
        assertThat(checkpoints.position("user-view", "inst-1")).isEqualTo(1L);
        assertThat(projection.appliedSeqs()).containsExactly(2L);
    }

    private ProjectionDispatcher dispatcher(RecordingProjection... projections) {
        return new ProjectionDispatcher(new ProjectionRegistry(List.of(projections)),
                checkpoints, failures);
    }

    private ProjectionDispatcher dispatcher(Projection projection) {
        return new ProjectionDispatcher(new ProjectionRegistry(List.of(projection)), checkpoints,
                failures);
    }

    private static Callable<Void> dispatch(ProjectionDispatcher dispatcher, CyclicBarrier start,
                                           List<DomainEvent> events) {
        return () -> {
            start.await();
            dispatcher.applyInTransaction(events);
            return null;
        };
    }

    private static DomainEvent event(long seq) {
        return event(seq, "inst-1", "User");
    }

    private static DomainEvent event(long seq, String aggregateType) {
        return event(seq, "inst-1", aggregateType);
    }

    private static DomainEvent event(long seq, String instId, String aggregateType) {
        return new DomainEvent("event-" + seq, seq, instId, aggregateType, "user-1", seq,
                "UserChanged", "{}", null, "admin-1", "Admin", OCCURRED_AT);
    }

    private static final class SeqRecordingProjection implements Projection {

        private final String name;
        private final List<Long> applied;

        private SeqRecordingProjection(String name, List<Long> applied) {
            this.name = name;
            this.applied = applied;
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        public void apply(DomainEvent event) {
            applied.add(event.seq());
        }
    }
}