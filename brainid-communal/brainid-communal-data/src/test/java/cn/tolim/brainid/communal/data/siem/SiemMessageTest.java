package cn.tolim.brainid.communal.data.siem;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SiemMessageTest {

    private static final Instant OCCURRED = Instant.parse("2026-01-02T03:04:05.678Z");

    @Test
    void rfc5424MessageCarriesFacilityPriorityTimestampAndMaskedPayload() {
        SiemTarget target = target(SiemProtocol.UDP, SiemFormat.RFC5424, 4, false);
        SiemEvent event = event("{\"username\":\"alice\",\"password\":\"hunter2\"}");

        String message = SiemMessage.format(target, event);

        assertThat(message).startsWith(
                "<38>1 2026-01-02T03:04:05.678Z brainid BrainID - USER_CREATED - {");
        assertThat(message).contains("\"eventId\":\"event-1\"");
        assertThat(message).contains("\"actorName\":\"admin\"");
        assertThat(message).contains("\"payload\":{\"username\":\"alice\",\"password\":\"***\"}");
        assertThat(message).doesNotContain("hunter2");
    }

    @Test
    void cefMessageUsesTheCefHeaderAndEscapedExtension() {
        SiemTarget target = target(SiemProtocol.TCP, SiemFormat.CEF, 1, true);
        SiemEvent event = event("{\"password\":\"hunter2\"}");

        String message = SiemMessage.format(target, event);

        assertThat(message).startsWith("CEF:0|BrainID|Management|1.0|USER_CREATED|USER_CREATED|5|"
                + "rt=" + OCCURRED.toEpochMilli() + " suser=admin");
        assertThat(message).contains("cs1Label=EventId cs1=event-1");
        assertThat(message).contains("cs2Label=InstId cs2=inst-1");
        assertThat(message).contains("cs3Label=Aggregate cs3=user");
        assertThat(message).contains("cs4Label=AggregateId cs4=user-1");
        assertThat(message).contains("msg={\"password\":\"***\"}");
        assertThat(message).doesNotContain("hunter2");
    }

    @Test
    void cefExtensionEscapesEqualsAndBackslashes() {
        SiemTarget target = target(SiemProtocol.TCP, SiemFormat.CEF, 1, false);
        SiemEvent event = new SiemEvent("event-1", "inst-1", null, "admin", "admin=root",
                "USER_CREATED", "user", "user-1", "{\"note\":\"a=b\\\\c\"}", OCCURRED);

        String message = SiemMessage.format(target, event);

        assertThat(message).contains("suser=admin\\=root");
        assertThat(message).contains("msg={\"note\":\"a\\=b\\\\\\\\c\"}");
    }

    @Test
    void refusesToFormatAnEventWhosePayloadIsNotJson() {
        SiemTarget target = target(SiemProtocol.UDP, SiemFormat.RFC5424, 1, false);
        SiemEvent event = event("{broken");

        assertThatThrownBy(() -> SiemMessage.format(target, event))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not valid JSON");
    }

    private static SiemTarget target(SiemProtocol protocol, SiemFormat format, int facility,
                                     boolean tls) {
        return new SiemTarget("target-1", "inst-1", "primary-siem", "siem.example.com", 514,
                protocol, format, facility, tls, SiemTarget.ACTIVE, "admin", OCCURRED);
    }

    private static SiemEvent event(String payload) {
        return new SiemEvent("event-1", "inst-1", null, "admin", "admin", "USER_CREATED", "user",
                "user-1", payload, OCCURRED);
    }
}