package cn.tolim.brainid.communal.event.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import cn.tolim.brainid.communal.event.EventPostgresTestSupport;
import cn.tolim.brainid.communal.event.domain.DomainEvent;
import cn.tolim.brainid.communal.event.domain.OutboxEvent;
import cn.tolim.brainid.communal.event.domain.OutboxStatus;
import org.junit.jupiter.api.Test;

class MybatisOutboxEventRepositoryIntegrationTest extends EventPostgresTestSupport {

    @Test
    void appendsPendingEventAndRoundTripsJsonbPayload() {
        Map<String, Object> payload = Map.of(
                "action", "created",
                "roles", List.of("admin", "auditor"),
                "context", Map.of("ip", "203.0.113.7", "mfa", true));

        OutboxEvent appended = outboxEvents.append(
                new DomainEvent("account.created", "account", "42", payload), NOW);

        assertThat(appended.id()).isPositive();
        assertThat(appended.eventType()).isEqualTo("account.created");
        assertThat(appended.aggregateType()).isEqualTo("account");
        assertThat(appended.aggregateId()).isEqualTo("42");
        assertThat(appended.status()).isEqualTo(OutboxStatus.PENDING);
        assertThat(appended.attempts()).isZero();
        assertThat(appended.nextAttemptAt()).isNull();
        assertThat(appended.occurredAt()).isEqualTo(NOW);
        assertThat(appended.createdAt()).isEqualTo(NOW);
        assertThat(appended.updatedAt()).isEqualTo(NOW);
        assertThat(appended.version()).isZero();

        OutboxEvent loaded = outboxEvents.find(appended.id()).orElseThrow();
        assertThat(loaded.payload()).isEqualTo(payload);
        assertThat(loaded.status()).isEqualTo(OutboxStatus.PENDING);
    }

    @Test
    void findsOnlyDuePendingEventsInOccurrenceOrder() {
        OutboxEvent earliest = appendPendingAt("account.created", NOW.minusSeconds(3));
        OutboxEvent scheduled = appendPendingAt("account.created", NOW.minusSeconds(2));
        outboxEvents.markRetry(scheduled.id(), 1, NOW.plusSeconds(30), NOW);
        OutboxEvent due = appendPendingAt("account.updated", NOW.minusSeconds(1));
        OutboxEvent published = appendPendingAt("account.created", NOW.minusSeconds(4));
        outboxEvents.markPublished(published.id(), NOW);
        OutboxEvent failed = appendPendingAt("account.created", NOW.minusSeconds(5));
        outboxEvents.markFailed(failed.id(), 3, NOW);

        List<OutboxEvent> found = outboxEvents.findDue(NOW, 10);

        assertThat(found).extracting(OutboxEvent::id).containsExactly(earliest.id(), due.id());
        assertThat(outboxEvents.findDue(NOW, 1)).extracting(OutboxEvent::id).containsExactly(earliest.id());
        assertThat(outboxEvents.findDue(NOW.plusSeconds(30), 10))
                .extracting(OutboxEvent::id)
                .containsExactly(earliest.id(), scheduled.id(), due.id());
    }

    @Test
    void markPublishedRecordsCompletionAndClearsSchedule() {
        OutboxEvent event = appendPendingAt("account.created", NOW.minusSeconds(5));
        outboxEvents.markRetry(event.id(), 1, NOW.minusSeconds(1), NOW.minusSeconds(4));

        outboxEvents.markPublished(event.id(), NOW);

        OutboxEventEntity entity = outboxEntity(event.id());
        assertThat(entity.getStatus()).isEqualTo(OutboxStatus.PUBLISHED.name());
        assertThat(entity.getAttempts()).isEqualTo(1);
        assertThat(entity.getNextAttemptAt()).isNull();
        assertThat(entity.getUpdatedAt()).isEqualTo(NOW);
        assertThat(entity.getVersion()).isEqualTo(2);
    }

    @Test
    void markRetryKeepsEventPendingAndSchedulesNextAttempt() {
        OutboxEvent event = appendPendingAt("account.created", NOW.minusSeconds(5));

        outboxEvents.markRetry(event.id(), 2, NOW.plusSeconds(60), NOW);

        OutboxEventEntity entity = outboxEntity(event.id());
        assertThat(entity.getStatus()).isEqualTo(OutboxStatus.PENDING.name());
        assertThat(entity.getAttempts()).isEqualTo(2);
        assertThat(entity.getNextAttemptAt()).isEqualTo(NOW.plusSeconds(60));
        assertThat(entity.getUpdatedAt()).isEqualTo(NOW);
        assertThat(outboxEvents.findDue(NOW, 10)).isEmpty();
    }

    @Test
    void markFailedRecordsExhaustedEvent() {
        OutboxEvent event = appendPendingAt("account.created", NOW.minusSeconds(5));

        outboxEvents.markFailed(event.id(), 3, NOW);

        OutboxEventEntity entity = outboxEntity(event.id());
        assertThat(entity.getStatus()).isEqualTo(OutboxStatus.FAILED.name());
        assertThat(entity.getAttempts()).isEqualTo(3);
        assertThat(entity.getNextAttemptAt()).isNull();
        assertThat(entity.getUpdatedAt()).isEqualTo(NOW);
    }

    @Test
    void returnsEmptyForUnknownEventId() {
        assertThat(outboxEvents.find(999_999L)).isEmpty();
    }

    @Test
    void rejectsNonPositiveFindDueLimit() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> outboxEvents.findDue(NOW, 0))
                .withMessage("limit must be positive");
    }

    private OutboxEvent appendPendingAt(String eventType, Instant occurredAt) {
        return outboxEvents.append(new DomainEvent(eventType, "account", "42", Map.of()), occurredAt);
    }
}