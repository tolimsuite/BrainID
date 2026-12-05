package cn.tolim.brainid.communal.data.event;

import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EventHashChainTest {

    private static final Instant NOW = Instant.parse("2026-01-05T09:00:00Z");

    private static final String HASH_KEY = "audit-hash-key";

    private final FakeEventRepository repository = new FakeEventRepository();

    private final EventStore store = new EventStore(repository,
            Clock.fixed(NOW, ZoneOffset.UTC), new NoOpTransactionManager(), HASH_KEY);

    @Test
    void linksEachAppendedEventToThePreviousHash() {
        EventRecord first = append("USER_CREATED", "alice");
        EventRecord second = append("USER_UPDATED", "alice-renamed");

        assertThat(first.previousHash()).isNull();
        assertThat(first.seq()).isEqualTo(1L);
        assertThat(second.seq()).isEqualTo(2L);
        assertThat(first.hash()).hasSize(64);
        assertThat(second.previousHash()).isEqualTo(first.hash());
        assertThat(second.hash()).isNotEqualTo(first.hash());
        assertThat(repository.events).containsExactly(first, second);
        assertThat(repository.lockCalls).containsExactly("inst-1", "inst-1");
    }

    @Test
    void verifiesAnUntouchedChain() {
        append("USER_CREATED", "alice");
        append("USER_UPDATED", "alice-renamed");

        ChainVerification verification = store.verifyChain("inst-1");

        assertThat(verification.valid()).isTrue();
        assertThat(verification.checked()).isEqualTo(2);
        assertThat(verification.firstBrokenId()).isNull();
    }

    @Test
    void detectsATamperedPayloadAndReportsTheFirstBrokenEvent() {
        append("USER_CREATED", "alice");
        EventRecord second = append("USER_UPDATED", "alice-renamed");
        repository.events.set(1, withPayload(second, "{\"name\":\"mallory\"}"));

        ChainVerification verification = store.verifyChain("inst-1");

        assertThat(verification.valid()).isFalse();
        assertThat(verification.checked()).isEqualTo(1);
        assertThat(verification.firstBrokenId()).isEqualTo(second.id());
    }

    @Test
    void detectsATamperedActorBecauseTheActorIsHashed() {
        append("USER_CREATED", "alice");
        EventRecord second = append("USER_UPDATED", "alice-renamed");
        repository.events.set(1, new EventRecord(second.id(), second.seq(), second.instId(),
                second.orgId(), second.actorId(), "mallory", second.eventType(),
                second.aggregate(), second.aggregateId(), second.payload(),
                second.previousHash(), second.hash(), second.occurredDate()));

        ChainVerification verification = store.verifyChain("inst-1");

        assertThat(verification.valid()).isFalse();
        assertThat(verification.firstBrokenId()).isEqualTo(second.id());
    }

    @Test
    void detectsATamperedSequenceBecauseTheSequenceIsHashed() {
        append("USER_CREATED", "alice");
        EventRecord second = append("USER_UPDATED", "alice-renamed");
        repository.events.set(1, new EventRecord(second.id(), second.seq() + 10,
                second.instId(), second.orgId(), second.actorId(), second.actorName(),
                second.eventType(), second.aggregate(), second.aggregateId(), second.payload(),
                second.previousHash(), second.hash(), second.occurredDate()));

        ChainVerification verification = store.verifyChain("inst-1");

        assertThat(verification.valid()).isFalse();
        assertThat(verification.firstBrokenId()).isEqualTo(second.id());
    }

    @Test
    void detectsATamperedPreviousHash() {
        append("USER_CREATED", "alice");
        EventRecord second = append("USER_UPDATED", "alice-renamed");
        repository.events.set(1, new EventRecord(second.id(), second.seq(), second.instId(),
                second.orgId(), second.actorId(), second.actorName(), second.eventType(),
                second.aggregate(), second.aggregateId(), second.payload(), "0".repeat(64),
                second.hash(), second.occurredDate()));

        ChainVerification verification = store.verifyChain("inst-1");

        assertThat(verification.valid()).isFalse();
        assertThat(verification.firstBrokenId()).isEqualTo(second.id());
    }

    @Test
    void keepsChainsOfDifferentInstancesIndependent() {
        EventRecord first = append("USER_CREATED", "alice");
        EventRecord other = store.append("inst-2", null, "user-2", "bob", "USER_CREATED",
                "user", "u-2", Map.of("name", "bob"));

        assertThat(other.previousHash()).isNull();
        assertThat(store.verifyChain("inst-1").checked()).isEqualTo(1);
        assertThat(store.verifyChain("inst-2").checked()).isEqualTo(1);
        assertThat(first.hash()).isNotEqualTo(other.hash());
    }

    @Test
    void hashesWithTheConfiguredHmacKey() {
        EventStore otherKey = new EventStore(new FakeEventRepository(),
                Clock.fixed(NOW, ZoneOffset.UTC), new NoOpTransactionManager(), "event-hash-key");

        EventRecord event = otherKey.append("inst-1", null, "user-1", "alice", "USER_CREATED",
                "user", "u-1", Map.of("name", "alice"));

        assertThat(event.hash()).hasSize(64).isNotEqualTo(append("USER_CREATED", "alice").hash());
        assertThat(otherKey.verifyChain("inst-1").valid()).isTrue();
    }

    @Test
    void refusesToHashWithoutAKey() {
        assertThatThrownBy(() -> new EventStore(new FakeEventRepository(),
                Clock.fixed(NOW, ZoneOffset.UTC), new NoOpTransactionManager(), " "))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("brainid.event.hash.key");
    }

    private EventRecord append(String eventType, String name) {
        return store.append("inst-1", "org-1", "user-1", "alice", eventType, "user", "u-1",
                Map.of("name", name));
    }

    private static EventRecord withPayload(EventRecord event, String payload) {
        return new EventRecord(event.id(), event.seq(), event.instId(), event.orgId(),
                event.actorId(), event.actorName(), event.eventType(), event.aggregate(),
                event.aggregateId(), payload, event.previousHash(), event.hash(),
                event.occurredDate());
    }

    private static final class NoOpTransactionManager implements PlatformTransactionManager {

        @Override
        public TransactionStatus getTransaction(TransactionDefinition definition) {
            return new SimpleTransactionStatus();
        }

        @Override
        public void commit(TransactionStatus status) {
        }

        @Override
        public void rollback(TransactionStatus status) {
        }
    }

    private static final class FakeEventRepository implements EventRepository {

        private final List<EventRecord> events = new ArrayList<>();
        private final List<String> lockCalls = new ArrayList<>();
        private long sequence;

        @Override
        public long nextSeq() {
            return ++sequence;
        }

        @Override
        public void lockChain(String instId) {
            lockCalls.add(instId);
        }

        @Override
        public String latestHash(String instId) {
            for (int index = events.size() - 1; index >= 0; index--) {
                EventRecord event = events.get(index);
                if (event.instId().equals(instId)) {
                    return event.hash();
                }
            }
            return null;
        }

        @Override
        public void insert(EventRecord event) {
            events.add(event);
        }

        @Override
        public EventRecord findById(String instId, String id) {
            return events.stream()
                    .filter(event -> event.instId().equals(instId) && event.id().equals(id))
                    .findFirst()
                    .orElse(null);
        }

        @Override
        public List<EventRecord> range(String instId, String eventType, Instant from, Instant to,
                                       int limit) {
            return events.stream()
                    .filter(event -> matches(event, instId, eventType, null, from, to))
                    .limit(limit)
                    .toList();
        }

        @Override
        public List<EventRecord> page(String instId, String eventType, String aggregate,
                                      Instant from, Instant to, int limit, int offset) {
            return events.stream()
                    .filter(event -> matches(event, instId, eventType, aggregate, from, to))
                    .skip(offset)
                    .limit(limit)
                    .toList();
        }

        @Override
        public long count(String instId, String eventType, String aggregate, Instant from,
                          Instant to) {
            return events.stream()
                    .filter(event -> matches(event, instId, eventType, aggregate, from, to))
                    .count();
        }

        @Override
        public List<EventRecord> chain(String instId) {
            return events.stream()
                    .filter(event -> event.instId().equals(instId))
                    .toList();
        }

        private static boolean matches(EventRecord event, String instId, String eventType,
                                       String aggregate, Instant from, Instant to) {
            boolean typeMatches = eventType == null || eventType.isBlank()
                    || event.eventType().equals(eventType);
            boolean aggregateMatches = aggregate == null || aggregate.isBlank()
                    || event.aggregate().equals(aggregate);
            boolean fromMatches = from == null || !event.occurredDate().isBefore(from);
            boolean toMatches = to == null || !event.occurredDate().isAfter(to);
            return event.instId().equals(instId) && typeMatches && aggregateMatches
                    && fromMatches && toMatches;
        }
    }
}