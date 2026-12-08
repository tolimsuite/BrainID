package cn.tolim.brainid.audit.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;

import cn.tolim.brainid.audit.PostgresAuditTestSupport;
import cn.tolim.brainid.audit.event.AuditEvent;
import cn.tolim.brainid.audit.event.AuditEventCodes;
import cn.tolim.brainid.audit.event.AuditOutcome;
import cn.tolim.brainid.audit.repository.AuditQuery;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AuditQueryServiceIntegrationTest extends PostgresAuditTestSupport {

    private static final Instant T0 = Instant.parse("2026-01-02T03:00:00Z");
    private static final Instant T10 = T0.plusSeconds(10);
    private static final Instant T20 = T0.plusSeconds(20);
    private static final Instant T30 = T0.plusSeconds(30);

    private AuditQueryService queryService;

    @BeforeEach
    void setUpQueryService() {
        queryService = new AuditQueryService(repository);
    }

    @Test
    void loginHistoryMergesBothOutcomesForTheActorNewestFirst() {
        append(T0, AuditEventCodes.LOGIN_SUCCEEDED, AuditOutcome.SUCCESS, "actor-1", "tenant-1");
        append(T10, AuditEventCodes.LOGIN_FAILED, AuditOutcome.FAILURE, "actor-1", "tenant-1");
        append(T20, AuditEventCodes.LOGIN_SUCCEEDED, AuditOutcome.SUCCESS, "actor-1", "tenant-1");
        append(T30, AuditEventCodes.LOGIN_SUCCEEDED, AuditOutcome.SUCCESS, "actor-2", "tenant-1");
        append(T30, AuditEventCodes.PERMISSION_CHANGED, AuditOutcome.SUCCESS, "actor-1", "tenant-1");

        List<AuditEvent> history = queryService.loginHistory("actor-1", 10);

        assertThat(history).extracting(AuditEvent::occurredAt).containsExactly(T20, T10, T0);
        assertThat(history).extracting(AuditEvent::outcome)
                .containsExactly(AuditOutcome.SUCCESS, AuditOutcome.FAILURE, AuditOutcome.SUCCESS);
    }

    @Test
    void loginHistoryKeepsOnlyTheNewestEntriesUpToTheLimit() {
        append(T0, AuditEventCodes.LOGIN_SUCCEEDED, AuditOutcome.SUCCESS, "actor-1", "tenant-1");
        append(T10, AuditEventCodes.LOGIN_FAILED, AuditOutcome.FAILURE, "actor-1", "tenant-1");
        append(T20, AuditEventCodes.LOGIN_SUCCEEDED, AuditOutcome.SUCCESS, "actor-1", "tenant-1");

        List<AuditEvent> history = queryService.loginHistory("actor-1", 2);

        assertThat(history).extracting(AuditEvent::occurredAt).containsExactly(T20, T10);
    }

    @Test
    void loginFailuresReturnsOnlyFailedLoginsForTheActor() {
        append(T0, AuditEventCodes.LOGIN_SUCCEEDED, AuditOutcome.SUCCESS, "actor-1", "tenant-1");
        append(T10, AuditEventCodes.LOGIN_FAILED, AuditOutcome.FAILURE, "actor-1", "tenant-1");
        append(T20, AuditEventCodes.LOGIN_FAILED, AuditOutcome.FAILURE, "actor-2", "tenant-1");

        List<AuditEvent> failures = queryService.loginFailures("actor-1", 10);

        assertThat(failures).extracting(AuditEvent::occurredAt).containsExactly(T10);
        assertThat(failures).extracting(AuditEvent::outcome).containsExactly(AuditOutcome.FAILURE);
    }

    @Test
    void adminEventsReturnsTenantEventsNewestFirst() {
        append(T0, AuditEventCodes.LOGIN_SUCCEEDED, AuditOutcome.SUCCESS, "actor-1", "tenant-1");
        append(T10, AuditEventCodes.PERMISSION_CHANGED, AuditOutcome.SUCCESS, "actor-2", "tenant-1");
        append(T20, AuditEventCodes.LOGIN_SUCCEEDED, AuditOutcome.SUCCESS, "actor-3", "tenant-2");

        List<AuditEvent> events = queryService.adminEvents("tenant-1", 10);

        assertThat(events).extracting(AuditEvent::occurredAt).containsExactly(T10, T0);
    }

    @Test
    void searchDelegatesFiltersToTheRepository() {
        append(T0, AuditEventCodes.LOGIN_SUCCEEDED, AuditOutcome.SUCCESS, "actor-1", "tenant-1");
        append(T10, AuditEventCodes.LOGIN_FAILED, AuditOutcome.FAILURE, "actor-1", "tenant-1");

        List<AuditEvent> found = queryService.search(
                new AuditQuery(null, null, null, AuditOutcome.FAILURE, null, null, 10));

        assertThat(found).extracting(AuditEvent::outcome).containsExactly(AuditOutcome.FAILURE);
    }
}