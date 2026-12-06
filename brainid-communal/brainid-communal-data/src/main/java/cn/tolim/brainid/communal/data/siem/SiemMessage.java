package cn.tolim.brainid.communal.data.siem;

import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

public final class SiemMessage {

    private static final int SEVERITY_INFORMATIONAL = 6;

    private static final int CEF_SEVERITY = 5;

    private static final DateTimeFormatter RFC5424_TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC);

    private SiemMessage() {
    }

    public static String format(SiemTarget target, SiemEvent event) {
        return target.format() == SiemFormat.CEF ? cef(event) : rfc5424(target, event);
    }

    static String rfc5424(SiemTarget target, SiemEvent event) {
        int priority = target.facility() * 8 + SEVERITY_INFORMATIONAL;
        return "<" + priority + ">1 " + RFC5424_TIME.format(event.occurredDate())
                + " brainid BrainID - " + event.eventType() + " - " + body(event);
    }

    static String cef(SiemEvent event) {
        return "CEF:0|BrainID|Management|1.0|" + header(event.eventType()) + "|"
                + header(event.eventType()) + "|" + CEF_SEVERITY + "|"
                + "rt=" + event.occurredDate().toEpochMilli()
                + " suser=" + extension(actor(event))
                + " cs1Label=EventId cs1=" + extension(event.id())
                + " cs2Label=InstId cs2=" + extension(event.instId())
                + " cs3Label=Aggregate cs3=" + extension(event.aggregate())
                + " cs4Label=AggregateId cs4=" + extension(event.aggregateId())
                + " msg=" + extension(SiemSanitizer.mask(event.payload()));
    }

    static String body(SiemEvent event) {
        return "{\"eventId\":" + quote(event.id())
                + ",\"eventType\":" + quote(event.eventType())
                + ",\"aggregate\":" + quote(event.aggregate())
                + ",\"aggregateId\":" + quote(event.aggregateId())
                + ",\"actorId\":" + quotedOrNull(event.actorId())
                + ",\"actorName\":" + quotedOrNull(event.actorName())
                + ",\"occurredAt\":" + quote(event.occurredDate().toString())
                + ",\"payload\":" + SiemSanitizer.mask(event.payload())
                + "}";
    }

    private static String actor(SiemEvent event) {
        return event.actorName() == null ? event.actorId() : event.actorName();
    }

    private static String quotedOrNull(String value) {
        return value == null ? "null" : quote(value);
    }

    private static String quote(String value) {
        StringBuilder out = new StringBuilder(value.length() + 2).append('"');
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            switch (character) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (character < 0x20) {
                        out.append(String.format("\\u%04x", (int) character));
                    } else {
                        out.append(character);
                    }
                }
            }
        }
        return out.append('"').toString();
    }

    private static String header(String value) {
        StringBuilder out = new StringBuilder(value.length());
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            switch (character) {
                case '\\' -> out.append("\\\\");
                case '|' -> out.append("\\|");
                case '\n', '\r' -> {
                }
                default -> out.append(character);
            }
        }
        return out.toString();
    }

    private static String extension(String value) {
        if (value == null || value.isEmpty()) {
            return "-";
        }
        StringBuilder out = new StringBuilder(value.length());
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            switch (character) {
                case '\\' -> out.append("\\\\");
                case '=' -> out.append("\\=");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                default -> out.append(character);
            }
        }
        return out.toString();
    }
}