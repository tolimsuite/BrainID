package cn.tolim.brainid.audit.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Instant;

import cn.tolim.brainid.audit.event.AuditEventCodes;
import cn.tolim.brainid.audit.event.AuditOutcome;
import org.junit.jupiter.api.Test;

class AuditQueryTest {

    private static final Instant FROM = Instant.parse("2026-01-01T00:00:00Z");
    private static final Instant TO = Instant.parse("2026-01-02T00:00:00Z");

    @Test
    void keepsValues() {
        AuditQuery query = new AuditQuery(
                "actor-1", "tenant-1", AuditEventCodes.LOGIN_FAILED, AuditOutcome.FAILURE,
                FROM, TO, 100, 20);

        assertThat(query.actorId()).isEqualTo("actor-1");
        assertThat(query.tenantId()).isEqualTo("tenant-1");
        assertThat(query.eventCode()).isEqualTo(AuditEventCodes.LOGIN_FAILED);
        assertThat(query.outcome()).isEqualTo(AuditOutcome.FAILURE);
        assertThat(query.from()).isEqualTo(FROM);
        assertThat(query.to()).isEqualTo(TO);
        assertThat(query.limit()).isEqualTo(100);
        assertThat(query.offset()).isEqualTo(20);
    }

    @Test
    void treatsOmittedOffsetAsAbsent() {
        AuditQuery query = new AuditQuery(null, null, null, null, null, null, 10);

        assertThat(query.offset()).isNull();
    }

    @Test
    void acceptsBoundaryLimits() {
        assertThat(new AuditQuery(null, null, null, null, null, null, AuditQuery.MIN_LIMIT, null).limit())
                .isEqualTo(AuditQuery.MIN_LIMIT);
        assertThat(new AuditQuery(null, null, null, null, null, null, AuditQuery.MAX_LIMIT, null).limit())
                .isEqualTo(AuditQuery.MAX_LIMIT);
    }

    @Test
    void rejectsLimitBelowMinimum() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new AuditQuery(null, null, null, null, null, null, 0, null))
                .withMessage("limit must be between 1 and 500 but was 0");
    }

    @Test
    void rejectsLimitAboveMaximum() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new AuditQuery(null, null, null, null, null, null, 501, null))
                .withMessage("limit must be between 1 and 500 but was 501");
    }

    @Test
    void acceptsZeroOffset() {
        assertThat(new AuditQuery(null, null, null, null, null, null, 10, 0).offset()).isZero();
    }

    @Test
    void rejectsNegativeOffset() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new AuditQuery(null, null, null, null, null, null, 10, -1))
                .withMessage("offset must not be negative but was -1");
    }

    @Test
    void rejectsFromAfterTo() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new AuditQuery(null, null, null, null, TO, FROM, 10, null))
                .withMessage("from must not be after to");
    }

    @Test
    void acceptsEqualFromAndTo() {
        AuditQuery query = new AuditQuery(null, null, null, null, FROM, FROM, 10, null);

        assertThat(query.from()).isEqualTo(query.to());
    }
}