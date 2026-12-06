package cn.tolim.brainid.sso.radius;

import cn.tolim.brainid.communal.data.radius.RadiusAccountingEvent;
import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RadiusAccountingEventsTest {

    private static final Instant RECEIVED_AT = Instant.parse("2026-01-01T00:00:00Z");

    @Test
    void parsesAStartEventWithAllSessionFields() throws UnknownHostException {
        RadiusPacket packet = packet(
                integer(RadiusProtocol.ATTRIBUTE_ACCT_STATUS_TYPE, RadiusProtocol.ACCT_STATUS_START),
                text(RadiusProtocol.ATTRIBUTE_ACCT_SESSION_ID, "sess-1"),
                text(RadiusProtocol.ATTRIBUTE_USER_NAME, "alice"),
                new RadiusAttribute(RadiusProtocol.ATTRIBUTE_NAS_IP_ADDRESS,
                        new byte[]{10, 0, 0, 1}),
                integer(RadiusProtocol.ATTRIBUTE_NAS_PORT, 7),
                integer(RadiusProtocol.ATTRIBUTE_ACCT_INPUT_OCTETS, 0xFFFFFFFFL),
                integer(RadiusProtocol.ATTRIBUTE_ACCT_OUTPUT_OCTETS, 1234),
                integer(RadiusProtocol.ATTRIBUTE_ACCT_SESSION_TIME, 60));

        Optional<RadiusAccountingEvent> parsed =
                RadiusAccountingEvents.parse(packet, RECEIVED_AT, source());

        assertThat(parsed).contains(new RadiusAccountingEvent("sess-1", "alice", "10.0.0.1", 7,
                "start", 4294967295L, 1234, 60, RECEIVED_AT));
    }

    @Test
    void parsesStopEvents() throws UnknownHostException {
        RadiusPacket packet = packet(
                integer(RadiusProtocol.ATTRIBUTE_ACCT_STATUS_TYPE, RadiusProtocol.ACCT_STATUS_STOP),
                text(RadiusProtocol.ATTRIBUTE_ACCT_SESSION_ID, "sess-2"));

        Optional<RadiusAccountingEvent> parsed =
                RadiusAccountingEvents.parse(packet, RECEIVED_AT, source());

        assertThat(parsed).get()
                .satisfies(event -> assertThat(event.status()).isEqualTo("stop"));
    }

    @Test
    void parsesInterimUpdateEvents() throws UnknownHostException {
        RadiusPacket packet = packet(
                integer(RadiusProtocol.ATTRIBUTE_ACCT_STATUS_TYPE,
                        RadiusProtocol.ACCT_STATUS_INTERIM_UPDATE),
                text(RadiusProtocol.ATTRIBUTE_ACCT_SESSION_ID, "sess-3"));

        Optional<RadiusAccountingEvent> parsed =
                RadiusAccountingEvents.parse(packet, RECEIVED_AT, source());

        assertThat(parsed).get()
                .satisfies(event -> assertThat(event.status()).isEqualTo("interim"));
    }

    @Test
    void unknownStatusIsIgnored() throws UnknownHostException {
        RadiusPacket packet = packet(integer(RadiusProtocol.ATTRIBUTE_ACCT_STATUS_TYPE, 7));

        assertThat(RadiusAccountingEvents.parse(packet, RECEIVED_AT, source())).isEmpty();
    }

    @Test
    void missingStatusTypeIsRejected() throws UnknownHostException {
        RadiusPacket packet = packet(text(RadiusProtocol.ATTRIBUTE_ACCT_SESSION_ID, "sess-4"));

        assertThatThrownBy(() -> RadiusAccountingEvents.parse(packet, RECEIVED_AT, source()))
                .isInstanceOf(RadiusPacketFormatException.class)
                .hasMessageContaining("Acct-Status-Type is required");
    }

    @Test
    void missingSessionIdIsRejected() throws UnknownHostException {
        RadiusPacket packet = packet(
                integer(RadiusProtocol.ATTRIBUTE_ACCT_STATUS_TYPE, RadiusProtocol.ACCT_STATUS_START));

        assertThatThrownBy(() -> RadiusAccountingEvents.parse(packet, RECEIVED_AT, source()))
                .isInstanceOf(RadiusPacketFormatException.class)
                .hasMessageContaining("Acct-Session-Id is required");
    }

    @Test
    void statusTypeMustBeFourBytes() throws UnknownHostException {
        RadiusPacket packet = packet(
                new RadiusAttribute(RadiusProtocol.ATTRIBUTE_ACCT_STATUS_TYPE, new byte[]{0, 1}),
                text(RadiusProtocol.ATTRIBUTE_ACCT_SESSION_ID, "sess-5"));

        assertThatThrownBy(() -> RadiusAccountingEvents.parse(packet, RECEIVED_AT, source()))
                .isInstanceOf(RadiusPacketFormatException.class)
                .hasMessageContaining("Acct-Status-Type must be 4 bytes");
    }

    @Test
    void nasIpFallsBackToThePacketSource() throws UnknownHostException {
        RadiusPacket packet = packet(
                integer(RadiusProtocol.ATTRIBUTE_ACCT_STATUS_TYPE, RadiusProtocol.ACCT_STATUS_START),
                text(RadiusProtocol.ATTRIBUTE_ACCT_SESSION_ID, "sess-6"));

        Optional<RadiusAccountingEvent> parsed =
                RadiusAccountingEvents.parse(packet, RECEIVED_AT, source());

        assertThat(parsed).get()
                .satisfies(event -> assertThat(event.nasIp()).isEqualTo("192.0.2.10"));
    }

    @Test
    void nasIpAttributeMustBeFourBytes() throws UnknownHostException {
        RadiusPacket packet = packet(
                integer(RadiusProtocol.ATTRIBUTE_ACCT_STATUS_TYPE, RadiusProtocol.ACCT_STATUS_START),
                text(RadiusProtocol.ATTRIBUTE_ACCT_SESSION_ID, "sess-7"),
                new RadiusAttribute(RadiusProtocol.ATTRIBUTE_NAS_IP_ADDRESS, new byte[]{10, 0, 0}));

        assertThatThrownBy(() -> RadiusAccountingEvents.parse(packet, RECEIVED_AT, source()))
                .isInstanceOf(RadiusPacketFormatException.class)
                .hasMessageContaining("NAS-IP-Address must be 4 bytes");
    }

    private static RadiusPacket packet(RadiusAttribute... attributes) {
        return new RadiusPacket(RadiusProtocol.ACCOUNTING_REQUEST, 7, new byte[16],
                List.of(attributes));
    }

    private static RadiusAttribute integer(int type, long value) {
        return new RadiusAttribute(type, new byte[]{
                (byte) (value >>> 24), (byte) (value >>> 16), (byte) (value >>> 8), (byte) value});
    }

    private static RadiusAttribute text(int type, String value) {
        return new RadiusAttribute(type, value.getBytes(StandardCharsets.UTF_8));
    }

    private static InetAddress source() throws UnknownHostException {
        return InetAddress.getByName("192.0.2.10");
    }
}