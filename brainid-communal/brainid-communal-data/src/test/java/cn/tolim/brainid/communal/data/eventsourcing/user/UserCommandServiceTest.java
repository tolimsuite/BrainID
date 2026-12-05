package cn.tolim.brainid.communal.data.eventsourcing.user;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.data.account.entity.ChangePassword;
import cn.tolim.brainid.communal.data.eventsourcing.Actor;
import cn.tolim.brainid.communal.data.eventsourcing.AggregateSnapshotRepository;
import cn.tolim.brainid.communal.data.eventsourcing.DomainEvent;
import cn.tolim.brainid.communal.data.eventsourcing.EventJson;
import cn.tolim.brainid.communal.data.eventsourcing.DomainEventRepository;
import cn.tolim.brainid.communal.data.eventsourcing.DomainEventStore;
import cn.tolim.brainid.communal.data.eventsourcing.ProjectionDispatcher;
import cn.tolim.brainid.communal.data.eventsourcing.SnapshotPolicy;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.jpa.query.Query;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class UserCommandServiceTest {

    private static final Actor ACTOR = new Actor("admin-1", "admin");

    private static final Instant OCCURRED_AT = Instant.parse("2026-02-01T10:15:30Z");

    private final StubEventRepository repository = new StubEventRepository();
    private final AggregateSnapshotRepository snapshots = mock(AggregateSnapshotRepository.class);
    private final DomainEventStore eventStore = new DomainEventStore(repository, snapshots,
            SnapshotPolicy.defaults(), Clock.fixed(OCCURRED_AT, ZoneOffset.UTC));
    private final ProjectionDispatcher dispatcher = mock(ProjectionDispatcher.class);
    private final UserInfoService userInfoService = mock(UserInfoService.class);
    private final UserCommandService service =
            new UserCommandService(eventStore, dispatcher, userInfoService);

    @Test
    void createAppendsTheCreatedEventWithTheFullUserState() {
        UserInfo user = user("user-1");
        user.setUsername("alice");
        user.setEmail("alice@example.test");
        user.setOrgId("org-1");
        user.setPassword("$2a$10$hash");

        service.create("inst-1", user, ACTOR);

        List<DomainEvent> stored = repository.load("user", "user-1");
        assertThat(stored).extracting(DomainEvent::eventType).containsExactly("USER_CREATED");
        assertThat(stored).extracting(DomainEvent::aggregateVersion).containsExactly(1L);
        assertThat(stored.getFirst().actorId()).isEqualTo("admin-1");
        assertThat(EventJson.readObject(stored.getFirst().payloadJson()))
                .containsEntry("id", "user-1")
                .containsEntry("instId", "inst-1")
                .containsEntry("username", "alice")
                .containsEntry("email", "alice@example.test")
                .containsEntry("orgId", "org-1")
                .containsEntry("password", "$2a$10$hash");
        verify(dispatcher).applyInTransaction(stored);
    }

    @Test
    void updateOnALegacyUserImportsTheStoredRowThenAppendsTheChange() {
        UserInfo existing = user("user-1");
        existing.setUsername("alice");
        existing.setEmail("alice@example.test");
        existing.setPassword("$2a$10$old");
        UserInfo change = new UserInfo();
        change.setId("user-1");
        change.setDisplayName("Alice Admin");

        service.update("inst-1", existing, change, ACTOR);

        List<DomainEvent> stored = repository.load("user", "user-1");
        assertThat(stored).extracting(DomainEvent::eventType)
                .containsExactly("USER_IMPORTED", "USER_UPDATED");
        assertThat(stored).extracting(DomainEvent::aggregateVersion).containsExactly(1L, 2L);
        assertThat(EventJson.readObject(stored.getFirst().payloadJson()))
                .containsEntry("password", "$2a$10$old");
        assertThat(EventJson.readObject(stored.getLast().payloadJson()))
                .containsEntry("username", "alice")
                .containsEntry("displayName", "Alice Admin")
                .doesNotContainKey("password");
    }

    @Test
    void updateOnATrackedUserAppendsOnlyTheChange() {
        service.create("inst-1", user("user-1"), ACTOR);
        UserInfo change = new UserInfo();
        change.setId("user-1");
        change.setDisplayName("Alice Admin");

        service.update("inst-1", user("user-1"), change, ACTOR);

        assertThat(repository.load("user", "user-1")).extracting(DomainEvent::eventType)
                .containsExactly("USER_CREATED", "USER_UPDATED");
        verifyNoInteractions(userInfoService);
    }

    @Test
    void updatePropagatesAConcurrentAppendAsAVersionConflict() {
        repository.store("inst-1", "user", "user-1", 1L, "USER_CREATED");
        repository.rejectNextInsert();

        assertThatThrownBy(() -> service.update("inst-1", user("user-1"), user("user-1"), ACTOR))
                .isInstanceOfSatisfying(ConflictException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("EVENT_VERSION_CONFLICT"));
        assertThat(repository.load("user", "user-1")).hasSize(1);
        verifyNoInteractions(dispatcher);
    }

    @Test
    void deleteOnALegacyUserImportsTheStoredRowThenAppendsTheDeletion() {
        when(userInfoService.get("user-1", "inst-1")).thenReturn(user("user-1"));

        service.delete("inst-1", List.of("user-1"), ACTOR);

        List<DomainEvent> stored = repository.load("user", "user-1");
        assertThat(stored).extracting(DomainEvent::eventType)
                .containsExactly("USER_IMPORTED", "USER_DELETED");
        assertThat(EventJson.readObject(stored.getLast().payloadJson()))
                .containsEntry("id", "user-1")
                .containsEntry("instId", "inst-1");
    }

    @Test
    void deleteSkipsTheLookupForATrackedUser() {
        repository.store("inst-1", "user", "user-1", 1L, "USER_CREATED");

        service.delete("inst-1", List.of("user-1"), ACTOR);

        assertThat(repository.load("user", "user-1")).extracting(DomainEvent::eventType)
                .containsExactly("USER_CREATED", "USER_DELETED");
        verifyNoInteractions(userInfoService);
    }

    @Test
    void changePasswordAppendsTheEncodedCredential() {
        UserInfo existing = user("user-1");
        existing.setUsername("alice");
        ChangePassword change = new ChangePassword("alice", "$2a$10$new");
        change.setPasswordSetType(0);
        change.setPasswordLastSetTime(Date.from(OCCURRED_AT));

        service.changePassword("inst-1", existing, change, ACTOR);

        List<DomainEvent> stored = repository.load("user", "user-1");
        assertThat(stored).extracting(DomainEvent::eventType)
                .containsExactly("USER_IMPORTED", "USER_PASSWORD_CHANGED");
        Map<String, Object> payload = EventJson.readObject(stored.getLast().payloadJson());
        assertThat(payload)
                .containsEntry("password", "$2a$10$new")
                .containsEntry("passwordSetType", 0)
                .containsEntry("passwordLastSetTime", OCCURRED_AT.toEpochMilli());
    }

    @Test
    void updateStatusAppendsTheStatusEventWithTheFullTargetState() {
        UserInfo existing = user("user-1");
        existing.setUsername("alice");
        existing.setStatus(1);

        service.updateStatus("inst-1", existing, 2, ACTOR);

        List<DomainEvent> stored = repository.load("user", "user-1");
        assertThat(stored).extracting(DomainEvent::eventType)
                .containsExactly("USER_IMPORTED", "USER_STATUS_CHANGED");
        assertThat(EventJson.readObject(stored.getLast().payloadJson()))
                .containsEntry("status", 2)
                .containsEntry("username", "alice");
        assertThat(existing.getStatus()).isEqualTo(1);
    }

    @Test
    void updateAuthnTypeAppendsTheAuthenticationTypeEvent() {
        service.updateAuthnType("inst-1", user("user-1"), 4, ACTOR);

        List<DomainEvent> stored = repository.load("user", "user-1");
        assertThat(stored).extracting(DomainEvent::eventType)
                .containsExactly("USER_IMPORTED", "USER_AUTHN_TYPE_CHANGED");
        assertThat(EventJson.readObject(stored.getLast().payloadJson()))
                .containsEntry("authnType", 4);
    }

    @Test
    void importUsersAssignsIdsAndAppendsOneImportedEventPerRow() {
        UserInfo first = new UserInfo();
        first.setUsername("alice");
        first.setPassword("$2a$10$a");
        UserInfo second = new UserInfo();
        second.setUsername("bob");
        second.setPassword("$2a$10$b");

        service.importUsers("inst-1", List.of(first, second), ACTOR);

        assertThat(first.getId()).isNotBlank();
        assertThat(second.getId()).isNotBlank();
        List<DomainEvent> stored = repository.all();
        assertThat(stored).extracting(DomainEvent::eventType)
                .containsExactly("USER_IMPORTED", "USER_IMPORTED");
        assertThat(EventJson.readObject(stored.getFirst().payloadJson()))
                .containsEntry("username", "alice")
                .containsEntry("password", "$2a$10$a");
        ArgumentCaptor<List<DomainEvent>> applied = eventsCaptor();
        verify(dispatcher).applyInTransaction(applied.capture());
        assertThat(applied.getValue()).extracting(DomainEvent::aggregateId)
                .containsExactly(first.getId(), second.getId());
    }

    @Test
    void bootstrapImportsOnlyUsersWithoutAStream() {
        when(userInfoService.query(any(Query.class)))
                .thenReturn(List.of(user("user-1"), user("user-2")));
        repository.store("inst-1", "user", "user-2", 1L, "USER_CREATED");

        assertThat(service.bootstrapUser("inst-1")).isEqualTo(1);

        assertThat(repository.load("user", "user-1")).extracting(DomainEvent::eventType)
                .containsExactly("USER_IMPORTED");
        assertThat(repository.load("user", "user-2")).extracting(DomainEvent::eventType)
                .containsExactly("USER_CREATED");
    }

    @Test
    void bootstrapStampsTheSystemActor() {
        when(userInfoService.query(any(Query.class))).thenReturn(List.of(user("user-1")));

        service.bootstrapUser("inst-1");

        assertThat(repository.load("user", "user-1").getFirst().actorId()).isEqualTo("system");
    }

    @SuppressWarnings("unchecked")
    private static ArgumentCaptor<List<DomainEvent>> eventsCaptor() {
        return (ArgumentCaptor<List<DomainEvent>>) (ArgumentCaptor<?>) ArgumentCaptor
                .forClass(List.class);
    }

    private static UserInfo user(String id) {
        UserInfo user = new UserInfo();
        user.setId(id);
        user.setInstId("inst-1");
        return user;
    }

    private static final class StubEventRepository implements DomainEventRepository {

        private static final Instant STORED_AT = Instant.parse("2026-02-01T10:00:00Z");

        private final List<DomainEvent> events = new ArrayList<>();
        private long nextSeq = 1L;
        private boolean rejectNextInsert;

        void rejectNextInsert() {
            rejectNextInsert = true;
        }

        void store(String instId, String aggregateType, String aggregateId, long version,
                   String eventType) {
            DomainEvent event = new DomainEvent("event-" + nextSeq, nextSeq, instId, aggregateType,
                    aggregateId, version, eventType, "{}", null, "admin-1", "admin", STORED_AT);
            nextSeq++;
            events.add(event);
        }

        List<DomainEvent> all() {
            return List.copyOf(events);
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
                    .filter(event -> aggregateType == null
                            || event.aggregateType().equals(aggregateType))
                    .filter(event -> aggregateId == null
                            || event.aggregateId().equals(aggregateId))
                    .filter(event -> eventType == null || event.eventType().equals(eventType))
                    .sorted(Comparator.comparingLong(DomainEvent::seq).reversed())
                    .skip(offset)
                    .limit(limit)
                    .toList();
        }

        @Override
        public long count(String instId, String aggregateType, String aggregateId,
                          String eventType) {
            return events.stream()
                    .filter(event -> event.instId().equals(instId))
                    .filter(event -> aggregateType == null
                            || event.aggregateType().equals(aggregateType))
                    .filter(event -> aggregateId == null
                            || event.aggregateId().equals(aggregateId))
                    .filter(event -> eventType == null || event.eventType().equals(eventType))
                    .count();
        }
    }
}