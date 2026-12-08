package cn.tolim.brainid.audit.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import cn.tolim.brainid.audit.PostgresAuditTestSupport;
import cn.tolim.brainid.audit.event.AuditEvent;
import cn.tolim.brainid.audit.event.AuditEventCodes;
import cn.tolim.brainid.audit.event.AuditOutcome;
import cn.tolim.brainid.audit.repository.AuditQuery;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AuditRetentionServiceIntegrationTest extends PostgresAuditTestSupport {

    private static final Instant T0 = Instant.parse("2026-01-02T03:00:00Z");

    private AuditRetentionService retentionService;

    @BeforeEach
    void setUpRetentionService() {
        retentionService = new AuditRetentionService(repository);
    }

    @Test
    void purgesOnlyEventsOlderThanTheCutoffAndReturnsTheCount() {
        append(T0, AuditEventCodes.LOGIN_SUCCEEDED, AuditOutcome.SUCCESS, "actor-1", "tenant-1");
        append(T0.plusSeconds(10), AuditEventCodes.LOGIN_FAILED, AuditOutcome.FAILURE, "actor-1", "tenant-1");
        append(T0.plusSeconds(20), AuditEventCodes.LOGIN_SUCCEEDED, AuditOutcome.SUCCESS, "actor-1", "tenant-1");

        int purged = retentionService.purgeBefore(T0.plusSeconds(15));

        assertThat(purged).isEqualTo(2);
        assertThat(repository.search(new AuditQuery(null, null, null, null, null, null, 10)))
                .extracting(AuditEvent::occurredAt)
                .containsExactly(T0.plusSeconds(20));
    }

    @Test
    void keepsEveryEventWhenTheCutoffPrecedesThem() {
        append(T0, AuditEventCodes.LOGIN_SUCCEEDED, AuditOutcome.SUCCESS, "actor-1", "tenant-1");
        append(T0.plusSeconds(10), AuditEventCodes.LOGIN_FAILED, AuditOutcome.FAILURE, "actor-1", "tenant-1");

        int purged = retentionService.purgeBefore(T0.minusSeconds(1));

        assertThat(purged).isZero();
        assertThat(repository.search(new AuditQuery(null, null, null, null, null, null, 10))).hasSize(2);
    }
}