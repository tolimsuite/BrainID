package cn.tolim.brainid.communal.data.eventsourcing.group;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.eventsourcing.Actor;
import cn.tolim.brainid.communal.data.eventsourcing.AggregateSnapshotRepository;
import cn.tolim.brainid.communal.data.eventsourcing.DomainEvent;
import cn.tolim.brainid.communal.data.eventsourcing.EventJson;
import cn.tolim.brainid.communal.data.eventsourcing.DomainEventRepository;
import cn.tolim.brainid.communal.data.eventsourcing.DomainEventStore;
import cn.tolim.brainid.communal.data.eventsourcing.ProjectionDispatcher;
import cn.tolim.brainid.communal.data.eventsourcing.SnapshotPolicy;
import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.service.GroupsService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class GroupCommandServiceTest {

    private static final Actor ACTOR = new Actor("admin-1", "admin");

    private final StubEventRepository repository = new StubEventRepository();
    private final AggregateSnapshotRepository snapshots = mock(AggregateSnapshotRepository.class);
    private final DomainEventStore eventStore = new DomainEventStore(repository, snapshots,
            SnapshotPolicy.defaults(),
            Clock.fixed(Instant.parse("2026-02-01T10:15:30Z"), ZoneOffset.UTC));
    private final ProjectionDispatcher dispatcher = mock(ProjectionDispatcher.class);
    private final GroupsService groupsService = mock(GroupsService.class);
    private final GroupCommandService service =
            new GroupCommandService(eventStore, dispatcher, groupsService);

    @Test
    void createAppendsTheCreatedEventAtVersionZero() {
        GroupState state = state("group-1", "/group-1/");

        service.create("inst-1", state, ACTOR);

        List<DomainEvent> stored = repository.load("group", "group-1");
        assertThat(stored).extracting(DomainEvent::eventType).containsExactly("GROUP_CREATED");
        assertThat(stored).extracting(DomainEvent::aggregateVersion).containsExactly(1L);
        assertThat(EventJson.readObject(stored.getFirst().payloadJson()))
                .containsEntry("id", "group-1")
                .containsEntry("groupCode", "code-group-1")
                .containsEntry("parentId", null)
                .containsEntry("codepath", "/group-1/")
                .containsEntry("status", 1);
        verify(dispatcher).applyInTransaction(stored);
    }

    @Test
    void updateImportsTheStoredStateBeforeTheChange() {
        GroupChange change = new GroupChange(state("group-1", "/group-1/"),
                state("group-1", "/parent-2/group-1/"));

        service.update("inst-1", change, List.of(), ACTOR);

        List<DomainEvent> stored = repository.load("group", "group-1");
        assertThat(stored).extracting(DomainEvent::eventType)
                .containsExactly("GROUP_IMPORTED", "GROUP_UPDATED");
        assertThat(stored).extracting(DomainEvent::aggregateVersion).containsExactly(1L, 2L);
        assertThat(EventJson.readObject(stored.getLast().payloadJson()))
                .containsEntry("codepath", "/parent-2/group-1/");
    }

    @Test
    void updateAppendsADescendantUpdateAsItsOwnAggregateEvent() {
        repository.store("inst-1", "group", "group-1", 1L, "GROUP_CREATED");
        repository.store("inst-1", "group", "group-2", 1L, "GROUP_CREATED");
        GroupChange change = new GroupChange(state("group-1", "/group-1/"),
                state("group-1", "/parent-2/group-1/"));
        GroupChange descendant = new GroupChange(state("group-2", "/group-1/group-2/"),
                state("group-2", "/parent-2/group-1/group-2/"));

        service.update("inst-1", change, List.of(descendant), ACTOR);

        assertThat(repository.load("group", "group-1"))
                .extracting(DomainEvent::eventType)
                .containsExactly("GROUP_CREATED", "GROUP_UPDATED");
        List<DomainEvent> descendantEvents = repository.load("group", "group-2");
        assertThat(descendantEvents).extracting(DomainEvent::eventType)
                .containsExactly("GROUP_CREATED", "GROUP_UPDATED");
        assertThat(EventJson.readObject(descendantEvents.getLast().payloadJson()))
                .containsEntry("codepath", "/parent-2/group-1/group-2/");
        ArgumentCaptor<List<DomainEvent>> applied = eventsCaptor();
        verify(dispatcher).applyInTransaction(applied.capture());
        assertThat(applied.getValue()).extracting(DomainEvent::aggregateId)
                .containsExactly("group-1", "group-2");
    }

    @Test
    void deleteImportsALegacyGroupThenAppendsTheDeletion() {
        when(groupsService.get("group-1", "inst-1")).thenReturn(group("group-1", "/group-1/"));

        service.delete("inst-1", "group-1", ACTOR);

        assertThat(repository.load("group", "group-1"))
                .extracting(DomainEvent::eventType)
                .containsExactly("GROUP_IMPORTED", "GROUP_DELETED");
    }

    @Test
    void deleteAppendsOnlyTheDeletionForAnEventedGroup() {
        repository.store("inst-1", "group", "group-1", 1L, "GROUP_CREATED");
        when(groupsService.get("group-1", "inst-1")).thenReturn(group("group-1", "/group-1/"));

        service.delete("inst-1", "group-1", ACTOR);

        assertThat(repository.load("group", "group-1"))
                .extracting(DomainEvent::eventType)
                .containsExactly("GROUP_CREATED", "GROUP_DELETED");
    }

    @Test
    void deleteRejectsAGroupThatIsNotStored() {
        when(groupsService.get("group-1", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.delete("inst-1", "group-1", ACTOR))
                .isInstanceOfSatisfying(NotFoundException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("GROUP_NOT_FOUND"));
        assertThat(repository.all()).isEmpty();
        verifyNoInteractions(dispatcher);
    }

    @Test
    void addMembersImportsALegacyGroupAndAppendsOneEventPerMember() {
        when(groupsService.get("group-1", "inst-1")).thenReturn(group("group-1", "/group-1/"));

        service.addMembers("inst-1", "group-1", List.of(new GroupMemberRef("user-1", "USER"),
                new GroupMemberRef("user-2", "USER")), ACTOR);

        List<DomainEvent> stored = repository.load("group", "group-1");
        assertThat(stored).extracting(DomainEvent::eventType)
                .containsExactly("GROUP_IMPORTED", "GROUP_MEMBER_ADDED", "GROUP_MEMBER_ADDED");
        assertThat(EventJson.readObject(stored.get(1).payloadJson()))
                .containsEntry("groupId", "group-1")
                .containsEntry("memberId", "user-1")
                .containsEntry("type", "USER");
    }

    @Test
    void addMembersAppendsOnlyMemberEventsForAnEventedGroup() {
        repository.store("inst-1", "group", "group-1", 1L, "GROUP_CREATED");

        service.addMembers("inst-1", "group-1",
                List.of(new GroupMemberRef("user-1", "USER")), ACTOR);

        assertThat(repository.load("group", "group-1"))
                .extracting(DomainEvent::eventType)
                .containsExactly("GROUP_CREATED", "GROUP_MEMBER_ADDED");
        verifyNoInteractions(groupsService);
    }

    @Test
    void removeMembersAppendsTheRemovalWithoutAStoredGroupRow() {
        when(groupsService.get("group-1", "inst-1")).thenReturn(null);

        service.removeMembers("inst-1", "group-1",
                List.of(new GroupMemberRef("user-1", "USER")), ACTOR);

        assertThat(repository.load("group", "group-1"))
                .extracting(DomainEvent::eventType)
                .containsExactly("GROUP_MEMBER_REMOVED");
    }

    @Test
    void bootstrapImportsOnlyGroupsWithoutAStream() {
        when(groupsService.query(any(Groups.class)))
                .thenReturn(List.of(group("group-1", "/group-1/"),
                        group("group-2", "/group-2/")));
        repository.store("inst-1", "group", "group-2", 1L, "GROUP_CREATED");

        assertThat(service.bootstrapGroup("inst-1", ACTOR)).isEqualTo(1);

        assertThat(repository.load("group", "group-1"))
                .extracting(DomainEvent::eventType)
                .containsExactly("GROUP_IMPORTED");
        assertThat(repository.load("group", "group-2"))
                .extracting(DomainEvent::eventType)
                .containsExactly("GROUP_CREATED");
    }

    @Test
    void appendConflictIsPropagatedWithoutRunningTheProjection() {
        repository.rejectNextInsert();

        assertThatThrownBy(() -> service.create("inst-1", state("group-1", "/group-1/"), ACTOR))
                .isInstanceOfSatisfying(ConflictException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("EVENT_VERSION_CONFLICT"));
        verifyNoInteractions(dispatcher);
    }

    @SuppressWarnings("unchecked")
    private static ArgumentCaptor<List<DomainEvent>> eventsCaptor() {
        return (ArgumentCaptor<List<DomainEvent>>) (ArgumentCaptor<?>) ArgumentCaptor
                .forClass(List.class);
    }

    private static GroupState state(String id, String codePath) {
        return new GroupState(id, "code-" + id, "Group " + id, "static", null, codePath,
                null, 1, null);
    }

    private static Groups group(String id, String codePath) {
        Groups group = new Groups();
        group.setId(id);
        group.setGroupCode("code-" + id);
        group.setGroupName("Group " + id);
        group.setCategory("static");
        group.setCodePath(codePath);
        group.setStatus(1);
        return group;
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