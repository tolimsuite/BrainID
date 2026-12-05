package cn.tolim.brainid.communal.data.eventsourcing.policy;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.authorization.PolicyDefinition;
import cn.tolim.brainid.communal.data.authorization.PolicyEngine;
import cn.tolim.brainid.communal.data.authorization.PolicyRepository;
import cn.tolim.brainid.communal.data.authorization.PolicyRule;
import cn.tolim.brainid.communal.data.eventsourcing.Actor;
import cn.tolim.brainid.communal.data.eventsourcing.AggregateSnapshotRepository;
import cn.tolim.brainid.communal.data.eventsourcing.DomainEvent;
import cn.tolim.brainid.communal.data.eventsourcing.EventJson;
import cn.tolim.brainid.communal.data.eventsourcing.DomainEventRepository;
import cn.tolim.brainid.communal.data.eventsourcing.DomainEventStore;
import cn.tolim.brainid.communal.data.eventsourcing.ProjectionDispatcher;
import cn.tolim.brainid.communal.data.eventsourcing.SnapshotPolicy;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PolicyCommandServiceTest {

    private static final Actor ACTOR = new Actor("admin-1", "admin");

    private static final PolicyDefinition DEFINITION = new PolicyDefinition("p", "user:sara",
            "brainid", "app-1", "read", "allow", null, null);

    private final StubEventRepository repository = new StubEventRepository();
    private final AggregateSnapshotRepository snapshots = mock(AggregateSnapshotRepository.class);
    private final DomainEventStore eventStore = new DomainEventStore(repository, snapshots,
            SnapshotPolicy.defaults(),
            Clock.fixed(Instant.parse("2026-02-01T10:15:30Z"), ZoneOffset.UTC));
    private final ProjectionDispatcher dispatcher = mock(ProjectionDispatcher.class);
    private final PolicyRepository policyRepository = mock(PolicyRepository.class);
    private final PolicyEngine policyEngine = mock(PolicyEngine.class);
    private final PolicyCommandService service = new PolicyCommandService(eventStore, dispatcher,
            policyRepository, policyEngine);

    @Test
    void addValidatesTheRuleAndAppendsTheAddedEvent() {
        PolicyState added = service.add("inst-1", DEFINITION, "admin-1", ACTOR);

        verify(policyEngine).validateDefinition(DEFINITION);
        List<DomainEvent> stored = repository.load("policy", added.id());
        assertThat(stored).extracting(DomainEvent::eventType).containsExactly("POLICY_ADDED");
        assertThat(EventJson.readObject(stored.getFirst().payloadJson()))
                .containsEntry("id", added.id())
                .containsEntry("ptype", "p")
                .containsEntry("v0", "user:sara")
                .containsEntry("v3", "read")
                .containsEntry("createdBy", "admin-1");
        verify(dispatcher).applyInTransaction(stored);
        verify(policyEngine).invalidate("inst-1");
    }

    @Test
    void addRejectsAnInvalidDefinitionWithoutAppending() {
        doThrow(new ValidationException("POLICY_TYPE_INVALID",
                "Policy type must be p or g: x"))
                .when(policyEngine).validateDefinition(DEFINITION);

        assertThatThrownBy(() -> service.add("inst-1", DEFINITION, "admin-1", ACTOR))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("POLICY_TYPE_INVALID"));
        assertThat(repository.all()).isEmpty();
        verifyNoInteractions(dispatcher);
        verify(policyEngine, never()).invalidate(anyString());
    }

    @Test
    void deleteImportsALegacyRuleThenAppendsTheDeletion() {
        when(policyRepository.findById("inst-1", "rule-1")).thenReturn(rule("rule-1", "g"));

        service.delete("inst-1", "rule-1", ACTOR);

        assertThat(repository.load("policy", "rule-1"))
                .extracting(DomainEvent::eventType)
                .containsExactly("POLICY_IMPORTED", "POLICY_DELETED");
        verify(policyEngine).invalidate("inst-1");
    }

    @Test
    void deleteAppendsOnlyTheDeletionForAnEventedRule() {
        repository.store("inst-1", "policy", "rule-1", 1L, "POLICY_ADDED");
        when(policyRepository.findById("inst-1", "rule-1")).thenReturn(rule("rule-1", "p"));

        service.delete("inst-1", "rule-1", ACTOR);

        assertThat(repository.load("policy", "rule-1"))
                .extracting(DomainEvent::eventType)
                .containsExactly("POLICY_ADDED", "POLICY_DELETED");
    }

    @Test
    void deleteRejectsARuleThatIsNotStored() {
        when(policyRepository.findById("inst-1", "rule-1")).thenReturn(null);

        assertThatThrownBy(() -> service.delete("inst-1", "rule-1", ACTOR))
                .isInstanceOfSatisfying(NotFoundException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("POLICY_RULE_NOT_FOUND"));
        assertThat(repository.all()).isEmpty();
        verifyNoInteractions(dispatcher);
        verify(policyEngine, never()).invalidate(anyString());
    }

    @Test
    void bootstrapImportsOnlyRulesWithoutAStreamAcrossBothTypes() {
        when(policyRepository.findByPtype("inst-1", "p")).thenReturn(List.of(rule("rule-1", "p")));
        when(policyRepository.findByPtype("inst-1", "g")).thenReturn(List.of(rule("rule-2", "g")));
        repository.store("inst-1", "policy", "rule-1", 1L, "POLICY_ADDED");

        assertThat(service.bootstrapPolicy("inst-1", ACTOR)).isEqualTo(1);

        assertThat(repository.load("policy", "rule-1"))
                .extracting(DomainEvent::eventType)
                .containsExactly("POLICY_ADDED");
        assertThat(repository.load("policy", "rule-2"))
                .extracting(DomainEvent::eventType)
                .containsExactly("POLICY_IMPORTED");
    }

    @Test
    void appendConflictIsPropagatedAndLeavesTheCacheUntouched() {
        repository.rejectNextInsert();

        assertThatThrownBy(() -> service.add("inst-1", DEFINITION, "admin-1", ACTOR))
                .isInstanceOfSatisfying(ConflictException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("EVENT_VERSION_CONFLICT"));
        verifyNoInteractions(dispatcher);
        verify(policyEngine, never()).invalidate(anyString());
    }

    private static PolicyRule rule(String id, String ptype) {
        return new PolicyRule(id, "inst-1", ptype, "user:sara", "brainid", "app-1", "read",
                "allow", null, null, "admin-1", Instant.parse("2026-02-01T10:00:00Z"));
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