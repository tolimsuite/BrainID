package cn.tolim.brainid.communal.data.eventsourcing.organization;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.data.eventsourcing.Actor;
import cn.tolim.brainid.communal.data.eventsourcing.AggregateSnapshotRepository;
import cn.tolim.brainid.communal.data.eventsourcing.DomainEvent;
import cn.tolim.brainid.communal.data.eventsourcing.EventJson;
import cn.tolim.brainid.communal.data.eventsourcing.DomainEventRepository;
import cn.tolim.brainid.communal.data.eventsourcing.DomainEventStore;
import cn.tolim.brainid.communal.data.eventsourcing.ProjectionDispatcher;
import cn.tolim.brainid.communal.data.eventsourcing.SnapshotPolicy;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.jpa.query.Query;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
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

class OrganizationCommandServiceTest {

    private static final Actor ACTOR = new Actor("admin-1", "admin");

    private final StubEventRepository repository = new StubEventRepository();
    private final AggregateSnapshotRepository snapshots = mock(AggregateSnapshotRepository.class);
    private final DomainEventStore eventStore = new DomainEventStore(repository, snapshots,
            SnapshotPolicy.defaults(),
            Clock.fixed(Instant.parse("2026-02-01T10:15:30Z"), ZoneOffset.UTC));
    private final ProjectionDispatcher dispatcher = mock(ProjectionDispatcher.class);
    private final OrganizationsService organizationsService = mock(OrganizationsService.class);
    private final OrganizationCommandService service =
            new OrganizationCommandService(eventStore, dispatcher, organizationsService);

    @Test
    void createAppendsTheCreatedEventWithTheFullOrganizationState() {
        Organizations organization = organization("org-1", "parent-1");
        organization.setOrgCode("CODE-1");
        organization.setCodePath("/parent-1/org-1/");
        organization.setNamePath("/Parent/Org 1/");

        service.create("inst-1", organization, ACTOR);

        List<DomainEvent> stored = repository.load("organization", "org-1");
        assertThat(stored).extracting(DomainEvent::eventType)
                .containsExactly("ORGANIZATION_CREATED");
        assertThat(stored).extracting(DomainEvent::aggregateVersion).containsExactly(1L);
        assertThat(EventJson.readObject(stored.getFirst().payloadJson()))
                .containsEntry("id", "org-1")
                .containsEntry("instId", "inst-1")
                .containsEntry("orgName", "Org org-1")
                .containsEntry("orgCode", "CODE-1")
                .containsEntry("parentId", "parent-1")
                .containsEntry("codePath", "/parent-1/org-1/")
                .containsEntry("namePath", "/Parent/Org 1/")
                .containsEntry("status", 1);
        verify(dispatcher).applyInTransaction(stored);
    }

    @Test
    void createAssignsAnIdWhenTheRequestCarriesNone() {
        Organizations organization = new Organizations();
        organization.setOrgName("Root department");
        organization.setInstId("inst-1");

        service.create("inst-1", organization, ACTOR);

        assertThat(organization.getId()).isNotBlank();
        assertThat(repository.load("organization", organization.getId()))
                .extracting(DomainEvent::eventType).containsExactly("ORGANIZATION_CREATED");
    }

    @Test
    void updateOnALegacyOrganizationImportsTheStoredRowThenAppendsTheChange() {
        Organizations existing = organization("org-1", "parent-1");
        existing.setCodePath("/parent-1/org-1/");
        Organizations change = new Organizations();
        change.setId("org-1");
        change.setOrgName("Renamed");

        service.update("inst-1", existing, change, ACTOR);

        List<DomainEvent> stored = repository.load("organization", "org-1");
        assertThat(stored).extracting(DomainEvent::eventType)
                .containsExactly("ORGANIZATION_IMPORTED", "ORGANIZATION_UPDATED");
        assertThat(stored).extracting(DomainEvent::aggregateVersion).containsExactly(1L, 2L);
        assertThat(EventJson.readObject(stored.getLast().payloadJson()))
                .containsEntry("orgName", "Renamed")
                .containsEntry("parentId", "parent-1")
                .containsEntry("codePath", "/parent-1/org-1/");
    }

    @Test
    void updateOnATrackedOrganizationAppendsOnlyTheChange() {
        service.create("inst-1", organization("org-1", "parent-1"), ACTOR);
        Organizations change = new Organizations();
        change.setId("org-1");
        change.setOrgName("Renamed");

        service.update("inst-1", organization("org-1", "parent-1"), change, ACTOR);

        assertThat(repository.load("organization", "org-1"))
                .extracting(DomainEvent::eventType)
                .containsExactly("ORGANIZATION_CREATED", "ORGANIZATION_UPDATED");
        verifyNoInteractions(organizationsService);
    }

    @Test
    void updateThatMovesTheNodeAppendsAnOrgPathChangedEvent() {
        Organizations existing = organization("org-1", "parent-1");
        existing.setCodePath("/parent-1/org-1/");
        Organizations change = new Organizations();
        change.setId("org-1");
        change.setParentId("parent-2");

        service.update("inst-1", existing, change, ACTOR);

        assertThat(repository.load("organization", "org-1"))
                .extracting(DomainEvent::eventType)
                .containsExactly("ORGANIZATION_IMPORTED", "ORGANIZATION_ORG_PATH_CHANGED");
    }

    @Test
    void updatePropagatesAConcurrentAppendAsAVersionConflict() {
        repository.store("inst-1", "organization", "org-1", 1L, "ORGANIZATION_CREATED");
        repository.rejectNextInsert();

        assertThatThrownBy(() -> service.update("inst-1", organization("org-1", "parent-1"),
                organization("org-1", "parent-1"), ACTOR))
                .isInstanceOfSatisfying(ConflictException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("EVENT_VERSION_CONFLICT"));
        verifyNoInteractions(dispatcher);
    }

    @Test
    void deleteOnALegacyOrganizationImportsTheStoredRowThenAppendsTheDeletion() {
        when(organizationsService.get("org-1", "inst-1"))
                .thenReturn(organization("org-1", "parent-1"));

        service.delete("inst-1", List.of("org-1"), ACTOR);

        List<DomainEvent> stored = repository.load("organization", "org-1");
        assertThat(stored).extracting(DomainEvent::eventType)
                .containsExactly("ORGANIZATION_IMPORTED", "ORGANIZATION_DELETED");
        assertThat(EventJson.readObject(stored.getLast().payloadJson()))
                .containsEntry("id", "org-1")
                .containsEntry("instId", "inst-1");
    }

    @Test
    void deleteSkipsTheLookupForATrackedOrganization() {
        repository.store("inst-1", "organization", "org-1", 1L, "ORGANIZATION_CREATED");

        service.delete("inst-1", List.of("org-1"), ACTOR);

        assertThat(repository.load("organization", "org-1"))
                .extracting(DomainEvent::eventType)
                .containsExactly("ORGANIZATION_CREATED", "ORGANIZATION_DELETED");
        verifyNoInteractions(organizationsService);
    }

    @Test
    void importOrganizationsAssignsIdsAndAppendsOneImportedEventPerRow() {
        Organizations first = new Organizations();
        first.setOrgName("First");
        Organizations second = new Organizations();
        second.setOrgName("Second");

        service.importOrganizations("inst-1", List.of(first, second), ACTOR);

        assertThat(first.getId()).isNotBlank();
        assertThat(second.getId()).isNotBlank();
        List<DomainEvent> stored = repository.all();
        assertThat(stored).extracting(DomainEvent::eventType)
                .containsExactly("ORGANIZATION_IMPORTED", "ORGANIZATION_IMPORTED");
        assertThat(EventJson.readObject(stored.getFirst().payloadJson()))
                .containsEntry("orgName", "First");
        ArgumentCaptor<List<DomainEvent>> applied = eventsCaptor();
        verify(dispatcher).applyInTransaction(applied.capture());
        assertThat(applied.getValue()).extracting(DomainEvent::aggregateId)
                .containsExactly(first.getId(), second.getId());
    }

    @Test
    void bootstrapImportsOnlyOrganizationsWithoutAStream() {
        when(organizationsService.query(any(Query.class)))
                .thenReturn(List.of(organization("org-1", "parent-1"),
                        organization("org-2", "parent-1")));
        repository.store("inst-1", "organization", "org-2", 1L, "ORGANIZATION_CREATED");

        assertThat(service.bootstrapOrganization("inst-1")).isEqualTo(1);

        assertThat(repository.load("organization", "org-1"))
                .extracting(DomainEvent::eventType).containsExactly("ORGANIZATION_IMPORTED");
        assertThat(repository.load("organization", "org-2"))
                .extracting(DomainEvent::eventType).containsExactly("ORGANIZATION_CREATED");
    }

    @SuppressWarnings("unchecked")
    private static ArgumentCaptor<List<DomainEvent>> eventsCaptor() {
        return (ArgumentCaptor<List<DomainEvent>>) (ArgumentCaptor<?>) ArgumentCaptor
                .forClass(List.class);
    }

    private static Organizations organization(String id, String parentId) {
        Organizations organization = new Organizations();
        organization.setId(id);
        organization.setInstId("inst-1");
        organization.setOrgName("Org " + id);
        organization.setParentId(parentId);
        organization.setStatus(1);
        return organization;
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