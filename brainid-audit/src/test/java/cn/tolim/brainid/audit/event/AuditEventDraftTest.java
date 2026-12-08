package cn.tolim.brainid.audit.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

class AuditEventDraftTest {

    private static final Instant OCCURRED_AT = Instant.parse("2026-01-02T03:04:05Z");

    @Test
    void keepsValuesAndCopiesDetails() {
        Map<String, Object> details = new HashMap<>(Map.of("method", "password"));

        AuditEventDraft draft = newDraft(details);
        details.put("method", "tampered");

        assertThat(draft.occurredAt()).isEqualTo(OCCURRED_AT);
        assertThat(draft.traceId()).isEqualTo("trace-1");
        assertThat(draft.actorId()).isEqualTo("actor-1");
        assertThat(draft.tenantId()).isEqualTo("tenant-1");
        assertThat(draft.eventCode()).isEqualTo(AuditEventCodes.LOGIN_SUCCEEDED);
        assertThat(draft.targetType()).isEqualTo("account");
        assertThat(draft.targetId()).isEqualTo("42");
        assertThat(draft.outcome()).isEqualTo(AuditOutcome.SUCCESS);
        assertThat(draft.details()).containsExactlyEntriesOf(Map.of("method", "password"));
    }

    @Test
    void normalizesNullDetailsToEmptyMap() {
        AuditEventDraft draft = newDraft(null);

        assertThat(draft.details()).isEmpty();
    }

    @Test
    void rejectsNullOccurredAt() {
        assertThatNullPointerException()
                .isThrownBy(() -> new AuditEventDraft(
                        null, "trace-1", "actor-1", "tenant-1",
                        AuditEventCodes.LOGIN_SUCCEEDED, "account", "42", AuditOutcome.SUCCESS, Map.of()))
                .withMessage("occurredAt must not be null");
    }

    @Test
    void rejectsBlankEventCode() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new AuditEventDraft(
                        OCCURRED_AT, "trace-1", "actor-1", "tenant-1",
                        " ", "account", "42", AuditOutcome.SUCCESS, Map.of()))
                .withMessage("eventCode must not be blank");
    }

    @Test
    void rejectsNullOutcome() {
        assertThatNullPointerException()
                .isThrownBy(() -> new AuditEventDraft(
                        OCCURRED_AT, "trace-1", "actor-1", "tenant-1",
                        AuditEventCodes.LOGIN_SUCCEEDED, "account", "42", null, Map.of()))
                .withMessage("outcome must not be null");
    }

    private static AuditEventDraft newDraft(Map<String, Object> details) {
        return new AuditEventDraft(
                OCCURRED_AT,
                "trace-1",
                "actor-1",
                "tenant-1",
                AuditEventCodes.LOGIN_SUCCEEDED,
                "account",
                "42",
                AuditOutcome.SUCCESS,
                details);
    }
}