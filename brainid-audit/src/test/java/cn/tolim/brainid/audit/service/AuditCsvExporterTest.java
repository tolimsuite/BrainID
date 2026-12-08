package cn.tolim.brainid.audit.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import cn.tolim.brainid.audit.event.AuditEvent;
import cn.tolim.brainid.audit.event.AuditEventCodes;
import cn.tolim.brainid.audit.event.AuditOutcome;
import org.junit.jupiter.api.Test;

class AuditCsvExporterTest {

    private static final Instant OCCURRED_AT = Instant.parse("2026-01-02T03:04:05Z");
    private static final String HEADER =
            "occurredAt,traceId,actorId,tenantId,eventCode,targetType,targetId,outcome,details";

    private final AuditCsvExporter exporter = new AuditCsvExporter();

    @Test
    void writesOnlyTheHeaderForNoEvents() {
        assertThat(exporter.export(List.of())).isEqualTo(HEADER + "\n");
    }

    @Test
    void writesEveryFieldOfEveryEvent() {
        AuditEvent first = event(1, "trace-1", "actor-1", "tenant-1", AuditEventCodes.LOGIN_SUCCEEDED,
                "account", "42", AuditOutcome.SUCCESS, Map.of("method", "password"));
        AuditEvent second = event(2, "trace-2", "actor-2", "tenant-2", AuditEventCodes.LOGIN_FAILED,
                "account", "43", AuditOutcome.FAILURE, Map.of());

        String csv = exporter.export(List.of(first, second));

        assertThat(csv).isEqualTo(HEADER + "\n"
                + "2026-01-02T03:04:05Z,trace-1,actor-1,tenant-1,LOGIN_SUCCEEDED,account,42,SUCCESS,"
                + "\"{\"\"method\"\":\"\"password\"\"}\"\n"
                + "2026-01-02T03:04:05Z,trace-2,actor-2,tenant-2,LOGIN_FAILED,account,43,FAILURE,{}\n");
    }

    @Test
    void writesEmptyCellsForAbsentValues() {
        AuditEvent event = new AuditEvent(1, OCCURRED_AT, null, null, null,
                AuditEventCodes.LOGIN_FAILED, null, null, AuditOutcome.FAILURE, Map.of());

        String csv = exporter.export(List.of(event));

        assertThat(csv).isEqualTo(HEADER + "\n"
                + "2026-01-02T03:04:05Z,,,,LOGIN_FAILED,,,FAILURE,{}\n");
    }

    @Test
    void quotesAndEscapesCellsWithCommasQuotesAndLineBreaks() {
        AuditEvent event = event(1, "trace,1", "actor \"one\"", "tenant\n1", AuditEventCodes.LOGIN_SUCCEEDED,
                "account", "id\r42", AuditOutcome.SUCCESS, Map.of());

        String csv = exporter.export(List.of(event));

        assertThat(csv).isEqualTo(HEADER + "\n"
                + "2026-01-02T03:04:05Z,\"trace,1\",\"actor \"\"one\"\"\",\"tenant\n1\","
                + "LOGIN_SUCCEEDED,account,\"id\r42\",SUCCESS,{}\n");
    }

    @Test
    void serializesDetailsAsCompactJson() {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("method", "password");
        details.put("mfa", true);
        details.put("roles", List.of("admin", "auditor"));
        AuditEvent event = event(1, "trace-1", "actor-1", "tenant-1", AuditEventCodes.PERMISSION_CHANGED,
                "account", "42", AuditOutcome.SUCCESS, details);

        String csv = exporter.export(List.of(event));

        assertThat(csv).contains(
                "\"{\"\"method\"\":\"\"password\"\",\"\"mfa\"\":true,"
                        + "\"\"roles\"\":[\"\"admin\"\",\"\"auditor\"\"]}\"");
    }

    private static AuditEvent event(
            long id,
            String traceId,
            String actorId,
            String tenantId,
            String eventCode,
            String targetType,
            String targetId,
            AuditOutcome outcome,
            Map<String, Object> details) {
        return new AuditEvent(id, OCCURRED_AT, traceId, actorId, tenantId,
                eventCode, targetType, targetId, outcome, details);
    }
}