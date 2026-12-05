package cn.tolim.brainid.communal.data.eventsourcing;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DomainEventStoreConcurrencyTest {

    private final FakeDomainEventRepository repository = new FakeDomainEventRepository();
    private final FakeAggregateSnapshotRepository snapshots = new FakeAggregateSnapshotRepository();
    private final DomainEventStore eventStore = new DomainEventStore(repository, snapshots,
            new SnapshotPolicy(3), Clock.fixed(Instant.parse("2026-02-01T10:15:30.123456789Z"),
            ZoneOffset.UTC));

    @Test
    void appendAssignsConsecutiveVersionsAndSequencesFromExpectedVersion() {
        List<DomainEvent> appended = eventStore.append("inst-1", "User", "user-1", 0L,
                List.of(EventDraft.of("UserCreated", Map.of("username", "ada")),
                        EventDraft.of("UserRenamed", Map.of("name", "Ada"))),
                new Actor("admin-1", "Admin"));

        assertThat(appended).extracting(DomainEvent::aggregateVersion)
                .containsExactly(1L, 2L);
        assertThat(appended).extracting(DomainEvent::seq).containsExactly(1L, 2L);
        assertThat(eventStore.currentVersion("User", "user-1")).isEqualTo(2L);
    }

    @Test
    void appendStoresActorPayloadAndTruncatedOccurrence() {
        List<DomainEvent> appended = eventStore.append("inst-1", "User", "user-1", 0L,
                List.of(EventDraft.of("UserCreated", Map.of("username", "ada"))),
                new Actor("admin-1", "Admin"));

        DomainEvent event = appended.getFirst();
        assertThat(event.id()).isNotBlank();
        assertThat(event.actorId()).isEqualTo("admin-1");
        assertThat(event.actorName()).isEqualTo("Admin");
        assertThat(event.payloadJson()).isEqualTo("{\"username\":\"ada\"}");
        assertThat(event.occurredDate()).isEqualTo(Instant.parse("2026-02-01T10:15:30.123Z"));
    }

    @Test
    void appendRejectsStaleExpectedVersion() {
        eventStore.append("inst-1", "User", "user-1", 0L,
                List.of(EventDraft.of("UserCreated", Map.of())), Actor.SYSTEM);

        assertThatThrownBy(() -> eventStore.append("inst-1", "User", "user-1", 0L,
                List.of(EventDraft.of("UserRenamed", Map.of())), Actor.SYSTEM))
                .isInstanceOfSatisfying(ConflictException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("EVENT_VERSION_CONFLICT"));
    }

    @Test
    void appendRejectsExpectedVersionAheadOfStoredVersion() {
        eventStore.append("inst-1", "User", "user-1", 0L,
                List.of(EventDraft.of("UserCreated", Map.of())), Actor.SYSTEM);

        assertThatThrownBy(() -> eventStore.append("inst-1", "User", "user-1", 5L,
                List.of(EventDraft.of("UserRenamed", Map.of())), Actor.SYSTEM))
                .isInstanceOfSatisfying(ConflictException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("EVENT_VERSION_CONFLICT"));
    }

    @Test
    void appendKeepsConstraintConflictFromTheRepository() {
        repository.rejectNextInsert();

        assertThatThrownBy(() -> eventStore.append("inst-1", "User", "user-1", 0L,
                List.of(EventDraft.of("UserCreated", Map.of())), Actor.SYSTEM))
                .isInstanceOfSatisfying(ConflictException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("EVENT_VERSION_CONFLICT"));
    }

    @Test
    void appendRequiresAtLeastOneDraft() {
        assertThatThrownBy(() -> eventStore.append("inst-1", "User", "user-1", 0L,
                List.of(), Actor.SYSTEM))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("EVENT_APPEND_INVALID"));
    }

    @Test
    void appendRejectsNegativeExpectedVersion() {
        assertThatThrownBy(() -> eventStore.append("inst-1", "User", "user-1", -1L,
                List.of(EventDraft.of("UserCreated", Map.of())), Actor.SYSTEM))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("EVENT_APPEND_INVALID"));
    }

    @Test
    void loadReturnsAggregateEventsInVersionOrder() {
        eventStore.append("inst-1", "User", "user-1", 0L,
                List.of(EventDraft.of("UserCreated", Map.of()),
                        EventDraft.of("UserRenamed", Map.of())),
                Actor.SYSTEM);
        eventStore.append("inst-1", "User", "user-2", 0L,
                List.of(EventDraft.of("UserCreated", Map.of())), Actor.SYSTEM);

        List<DomainEvent> loaded = eventStore.load("User", "user-1");

        assertThat(loaded).extracting(DomainEvent::aggregateVersion).containsExactly(1L, 2L);
        assertThat(loaded).allSatisfy(event -> assertThat(event.aggregateId())
                .isEqualTo("user-1"));
    }

    @Test
    void readAfterReturnsOnlyLaterSequencesOfTheTenant() {
        eventStore.append("inst-1", "User", "user-1", 0L,
                List.of(EventDraft.of("UserCreated", Map.of())), Actor.SYSTEM);
        eventStore.append("inst-1", "User", "user-1", 1L,
                List.of(EventDraft.of("UserRenamed", Map.of())), Actor.SYSTEM);
        eventStore.append("inst-2", "User", "user-9", 0L,
                List.of(EventDraft.of("UserCreated", Map.of())), Actor.SYSTEM);

        assertThat(eventStore.readAfter("inst-1", 1L, 10))
                .extracting(DomainEvent::seq)
                .containsExactly(2L);
        assertThat(eventStore.readAfter("inst-2", 0L, 10))
                .extracting(DomainEvent::seq)
                .containsExactly(3L);
    }

    @Test
    void readAfterRequiresATenant() {
        assertThatThrownBy(() -> eventStore.readAfter(" ", 0L, 10))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("EVENT_READ_LIMIT_INVALID"));
    }

    @Test
    void appendSnapshotsTheLatestPayloadAtTheConfiguredVersion() {
        eventStore.append("inst-1", "User", "user-1", 0L,
                List.of(EventDraft.of("UserCreated", Map.of("username", "ada")),
                        EventDraft.of("UserRenamed", Map.of("displayName", "Ada"))),
                Actor.SYSTEM);

        assertThat(snapshots.find("User", "user-1")).isEmpty();

        eventStore.append("inst-1", "User", "user-1", 2L,
                List.of(EventDraft.of("UserRenamed", Map.of("displayName", "Ada L"))),
                Actor.SYSTEM);

        assertThat(snapshots.find("User", "user-1")).get().satisfies(snapshot -> {
            assertThat(snapshot.version()).isEqualTo(3L);
            assertThat(snapshot.stateJson()).isEqualTo("{\"displayName\":\"Ada L\"}");
        });
    }

    @Test
    void appendSkipsTheSnapshotWhenTheInsertFails() {
        eventStore.append("inst-1", "User", "user-1", 0L,
                List.of(EventDraft.of("UserCreated", Map.of()),
                        EventDraft.of("UserRenamed", Map.of())),
                Actor.SYSTEM);
        repository.rejectNextInsert();

        assertThatThrownBy(() -> eventStore.append("inst-1", "User", "user-1", 2L,
                List.of(EventDraft.of("UserRenamed", Map.of())), Actor.SYSTEM))
                .isInstanceOfSatisfying(ConflictException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("EVENT_VERSION_CONFLICT"));

        assertThat(snapshots.find("User", "user-1")).isEmpty();
    }
}