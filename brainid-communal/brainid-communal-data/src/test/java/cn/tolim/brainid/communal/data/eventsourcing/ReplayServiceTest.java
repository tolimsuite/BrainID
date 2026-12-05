package cn.tolim.brainid.communal.data.eventsourcing;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReplayServiceTest {

    private final FakeDomainEventRepository repository = new FakeDomainEventRepository();
    private final FakeProjectionCheckpointRepository checkpoints =
            new FakeProjectionCheckpointRepository();

    @Test
    void projectionsReportPositionAndLagForTheTenant() {
        repository.store("inst-1", "User", "user-1", 1L, "UserCreated");
        repository.store("inst-1", "User", "user-1", 2L, "UserRenamed");
        repository.store("inst-1", "Group", "group-1", 1L, "GroupCreated");
        repository.store("inst-2", "User", "user-9", 1L, "UserCreated");
        checkpoints.save("user-view", "inst-1", 2L);
        ReplayService service = service(new RecordingProjection("user-view"));

        List<ReplayService.ProjectionStatus> statuses = service.projections("inst-1");

        assertThat(statuses).singleElement().satisfies(status -> {
            assertThat(status.name()).isEqualTo("user-view");
            assertThat(status.position()).isEqualTo(2L);
            assertThat(status.lag()).isEqualTo(1L);
        });
    }

    @Test
    void projectionsReadTheCheckpointOfTheRequestedTenant() {
        repository.store("inst-1", "User", "user-1", 1L, "UserCreated");
        repository.store("inst-2", "User", "user-9", 1L, "UserCreated");
        repository.store("inst-2", "User", "user-9", 2L, "UserRenamed");
        checkpoints.save("user-view", "inst-1", 1L);
        ReplayService service = service(new RecordingProjection("user-view"));

        assertThat(service.projections("inst-1")).singleElement().satisfies(status -> {
            assertThat(status.position()).isEqualTo(1L);
            assertThat(status.lag()).isZero();
        });
        assertThat(service.projections("inst-2")).singleElement().satisfies(status -> {
            assertThat(status.position()).isZero();
            assertThat(status.lag()).isEqualTo(3L);
        });
    }

    @Test
    void dryRunCountsEventsWithoutApplyingOrMovingTheCheckpoint() {
        repository.store("inst-1", "User", "user-1", 1L, "UserCreated");
        repository.store("inst-1", "User", "user-1", 2L, "UserRenamed");
        RecordingProjection projection = new RecordingProjection("user-view");

        ReplayService.ReplayOutcome outcome =
                service(projection).replay("inst-1", "user-view", 0L, true, 100);

        assertThat(outcome.applied()).isEqualTo(2L);
        assertThat(outcome.position()).isZero();
        assertThat(projection.appliedSeqs()).isEmpty();
        assertThat(checkpoints.position("user-view", "inst-1")).isZero();
    }

    @Test
    void replayAppliesEventsAndAdvancesCheckpointToTheLastSequence() {
        repository.store("inst-1", "User", "user-1", 1L, "UserCreated");
        repository.store("inst-1", "User", "user-1", 2L, "UserRenamed");
        repository.store("inst-1", "Group", "group-1", 1L, "GroupCreated");
        RecordingProjection projection = new RecordingProjection("user-view");
        ReplayService service = service(projection);

        ReplayService.ReplayOutcome first = service.replay("inst-1", "user-view", 0L, false, 2);
        ReplayService.ReplayOutcome second = service.replay("inst-1", "user-view", first.position(),
                false, 2);

        assertThat(first.applied()).isEqualTo(2L);
        assertThat(first.position()).isEqualTo(2L);
        assertThat(second.applied()).isEqualTo(1L);
        assertThat(second.position()).isEqualTo(3L);
        assertThat(projection.appliedSeqs()).containsExactly(1L, 2L, 3L);
        assertThat(checkpoints.position("user-view", "inst-1")).isEqualTo(3L);
    }

    @Test
    void replayIgnoresEventsOfOtherTenants() {
        repository.store("inst-1", "User", "user-1", 1L, "UserCreated");
        repository.store("inst-2", "User", "user-9", 1L, "UserCreated");
        repository.store("inst-2", "User", "user-9", 2L, "UserRenamed");
        repository.store("inst-1", "User", "user-1", 2L, "UserRenamed");
        RecordingProjection projection = new RecordingProjection("user-view");

        ReplayService.ReplayOutcome outcome =
                service(projection).replay("inst-1", "user-view", 0L, false, 100);

        assertThat(outcome.applied()).isEqualTo(2L);
        assertThat(outcome.position()).isEqualTo(4L);
        assertThat(projection.appliedSeqs()).containsExactly(1L, 4L);
        assertThat(checkpoints.position("user-view", "inst-1")).isEqualTo(4L);
        assertThat(checkpoints.position("user-view", "inst-2")).isZero();
    }

    @Test
    void replaySkipsUnsupportedAggregateTypesButAdvancesCheckpoint() {
        repository.store("inst-1", "User", "user-1", 1L, "UserCreated");
        repository.store("inst-1", "Group", "group-1", 1L, "GroupCreated");
        RecordingProjection projection = new RecordingProjection("user-view", Set.of("User"));

        ReplayService.ReplayOutcome outcome =
                service(projection).replay("inst-1", "user-view", 0L, false, 100);

        assertThat(outcome.applied()).isEqualTo(1L);
        assertThat(outcome.position()).isEqualTo(2L);
        assertThat(projection.appliedSeqs()).containsExactly(1L);
    }

    @Test
    void replayRejectsUnknownProjection() {
        assertThatThrownBy(() -> service(new RecordingProjection("user-view"))
                .replay("inst-1", "orders-view", 0L, false, 100))
                .isInstanceOfSatisfying(NotFoundException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("PROJECTION_NOT_FOUND"));
    }

    @Test
    void replayRejectsMaxEventsOutsideTheWindow() {
        ReplayService service = service(new RecordingProjection("user-view"));

        assertThatThrownBy(() -> service.replay("inst-1", "user-view", 0L, false, 0))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("PROJECTION_REPLAY_INVALID"));
        assertThatThrownBy(() -> service.replay("inst-1", "user-view", 0L, false,
                ReplayService.MAX_REPLAY_EVENTS + 1))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("PROJECTION_REPLAY_INVALID"));
    }

    @Test
    void replayRejectsAnEmptyTenant() {
        ReplayService service = service(new RecordingProjection("user-view"));

        assertThatThrownBy(() -> service.replay(" ", "user-view", 0L, false, 100))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("PROJECTION_REPLAY_INVALID"));
        assertThatThrownBy(() -> service.projections(null))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("PROJECTION_REPLAY_INVALID"));
    }

    @Test
    void replayAggregateAppliesOnlyThatAggregateAndKeepsTheGlobalCheckpoint() {
        repository.store("inst-1", "User", "user-1", 1L, "UserCreated");
        repository.store("inst-1", "User", "user-2", 1L, "UserCreated");
        repository.store("inst-1", "User", "user-1", 2L, "UserRenamed");
        RecordingProjection projection = new RecordingProjection("user-view");

        long applied = service(projection).replayAggregate("user-view", "User", "user-1");

        assertThat(applied).isEqualTo(2L);
        assertThat(projection.appliedSeqs()).containsExactly(1L, 3L);
        assertThat(checkpoints.position("user-view", "inst-1")).isZero();
    }

    @Test
    void replayAggregateDryRunCountsWithoutApplying() {
        repository.store("inst-1", "User", "user-1", 1L, "UserCreated");
        RecordingProjection projection = new RecordingProjection("user-view");

        long applied = service(projection).replayAggregate("user-view", "User", "user-1", true);

        assertThat(applied).isEqualTo(1L);
        assertThat(projection.appliedSeqs()).isEmpty();
    }

    private ReplayService service(RecordingProjection projection) {
        return new ReplayService(new ProjectionRegistry(List.of(projection)), repository,
                checkpoints);
    }
}