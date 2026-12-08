package cn.tolim.brainid.audit.service;

import java.util.List;

import cn.tolim.brainid.audit.event.AuditEvent;
import tools.jackson.databind.json.JsonMapper;

public final class AuditCsvExporter {

    public static final String HEADER =
            "occurredAt,traceId,actorId,tenantId,eventCode,targetType,targetId,outcome,details";

    private static final JsonMapper JSON = JsonMapper.builder().build();

    public String export(List<AuditEvent> events) {
        StringBuilder csv = new StringBuilder(HEADER).append('\n');
        for (AuditEvent event : events) {
            csv.append(cell(event.occurredAt().toString()))
                    .append(',').append(cell(event.traceId()))
                    .append(',').append(cell(event.actorId()))
                    .append(',').append(cell(event.tenantId()))
                    .append(',').append(cell(event.eventCode()))
                    .append(',').append(cell(event.targetType()))
                    .append(',').append(cell(event.targetId()))
                    .append(',').append(cell(event.outcome().name()))
                    .append(',').append(cell(JSON.writeValueAsString(event.details())))
                    .append('\n');
        }
        return csv.toString();
    }

    private static String cell(String value) {
        if (value == null) {
            return "";
        }
        boolean needsQuotes = value.indexOf(',') >= 0 || value.indexOf('"') >= 0
                || value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0;
        if (!needsQuotes) {
            return value;
        }
        return '"' + value.replace("\"", "\"\"") + '"';
    }
}