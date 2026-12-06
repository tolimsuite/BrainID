package cn.tolim.brainid.sso.radius;

import cn.tolim.brainid.communal.data.radius.RadiusAccountingEvent;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

final class RadiusAccountingEvents {

    static final int INTEGER_LENGTH = 4;

    private RadiusAccountingEvents() {
    }

    // Only session lifecycle events carry the fields the accounting table models.
    static Optional<RadiusAccountingEvent> parse(RadiusPacket request, Instant receivedAt,
                                                 InetAddress source) {
        List<RadiusAttribute> statusAttributes =
                request.attributes(RadiusProtocol.ATTRIBUTE_ACCT_STATUS_TYPE);
        if (statusAttributes.isEmpty()) {
            throw new RadiusPacketFormatException("Acct-Status-Type is required");
        }
        String status = statusName(integer(statusAttributes.get(0), "Acct-Status-Type"));
        if (status == null) {
            return Optional.empty();
        }
        String sessionId = text(request, RadiusProtocol.ATTRIBUTE_ACCT_SESSION_ID);
        if (sessionId == null) {
            throw new RadiusPacketFormatException("Acct-Session-Id is required");
        }
        return Optional.of(new RadiusAccountingEvent(
                sessionId,
                text(request, RadiusProtocol.ATTRIBUTE_USER_NAME),
                nasIp(request, source),
                (int) optionalInteger(request, RadiusProtocol.ATTRIBUTE_NAS_PORT, "NAS-Port"),
                status,
                optionalInteger(request, RadiusProtocol.ATTRIBUTE_ACCT_INPUT_OCTETS,
                        "Acct-Input-Octets"),
                optionalInteger(request, RadiusProtocol.ATTRIBUTE_ACCT_OUTPUT_OCTETS,
                        "Acct-Output-Octets"),
                optionalInteger(request, RadiusProtocol.ATTRIBUTE_ACCT_SESSION_TIME,
                        "Acct-Session-Time"),
                receivedAt));
    }

    private static String statusName(long statusType) {
        if (statusType == RadiusProtocol.ACCT_STATUS_START) {
            return "start";
        }
        if (statusType == RadiusProtocol.ACCT_STATUS_STOP) {
            return "stop";
        }
        if (statusType == RadiusProtocol.ACCT_STATUS_INTERIM_UPDATE) {
            return "interim";
        }
        return null;
    }

    private static String text(RadiusPacket request, int attributeType) {
        List<RadiusAttribute> attributes = request.attributes(attributeType);
        if (attributes.isEmpty()) {
            return null;
        }
        return new String(attributes.get(0).value(), StandardCharsets.UTF_8);
    }

    private static String nasIp(RadiusPacket request, InetAddress source) {
        List<RadiusAttribute> attributes = request.attributes(RadiusProtocol.ATTRIBUTE_NAS_IP_ADDRESS);
        if (attributes.isEmpty()) {
            return source.getHostAddress();
        }
        byte[] value = attributes.get(0).value();
        if (value.length != INTEGER_LENGTH) {
            throw new RadiusPacketFormatException("NAS-IP-Address must be 4 bytes");
        }
        try {
            return InetAddress.getByAddress(value).getHostAddress();
        } catch (UnknownHostException exception) {
            throw new RadiusPacketFormatException("NAS-IP-Address is not an IPv4 address");
        }
    }

    private static long optionalInteger(RadiusPacket request, int attributeType, String name) {
        List<RadiusAttribute> attributes = request.attributes(attributeType);
        if (attributes.isEmpty()) {
            return 0;
        }
        return integer(attributes.get(0), name);
    }

    // RFC 2866 counters are unsigned 32-bit values, so they widen into a long without sign loss.
    private static long integer(RadiusAttribute attribute, String name) {
        byte[] value = attribute.value();
        if (value.length != INTEGER_LENGTH) {
            throw new RadiusPacketFormatException(name + " must be 4 bytes");
        }
        return Integer.toUnsignedLong(((value[0] & 0xFF) << 24) | ((value[1] & 0xFF) << 16)
                | ((value[2] & 0xFF) << 8) | (value[3] & 0xFF));
    }
}