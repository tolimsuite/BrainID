package cn.tolim.brainid.sso.radius;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class RadiusPacketCodec {

    public RadiusPacket parse(byte[] datagram) {
        if (datagram.length > RadiusProtocol.MAX_PACKET_LENGTH) {
            throw new RadiusPacketFormatException(
                    "RADIUS packet exceeds " + RadiusProtocol.MAX_PACKET_LENGTH + " bytes");
        }
        if (datagram.length < RadiusProtocol.HEADER_LENGTH) {
            throw new RadiusPacketFormatException("RADIUS packet is shorter than the header");
        }
        int length = readUnsignedShort(datagram, 2);
        if (length != datagram.length) {
            throw new RadiusPacketFormatException(
                    "RADIUS packet declares " + length + " bytes but carries " + datagram.length);
        }
        List<RadiusAttribute> attributes = new ArrayList<>();
        int offset = RadiusProtocol.HEADER_LENGTH;
        while (offset < length) {
            if (length - offset < 2) {
                throw new RadiusPacketFormatException("RADIUS attribute header is truncated");
            }
            int type = datagram[offset] & 0xFF;
            int attributeLength = datagram[offset + 1] & 0xFF;
            if (attributeLength < 2 || offset + attributeLength > length) {
                throw new RadiusPacketFormatException(
                        "RADIUS attribute " + type + " has an invalid length");
            }
            attributes.add(new RadiusAttribute(type,
                    Arrays.copyOfRange(datagram, offset + 2, offset + attributeLength)));
            offset += attributeLength;
        }
        return new RadiusPacket(
                datagram[0] & 0xFF,
                datagram[1] & 0xFF,
                Arrays.copyOfRange(datagram, 4, RadiusProtocol.HEADER_LENGTH),
                attributes);
    }

    public byte[] encode(RadiusPacket packet) {
        return encode(packet.code(), packet.identifier(), packet.authenticator(),
                packet.attributes());
    }

    public byte[] encode(int code, int identifier, byte[] authenticator,
                         List<RadiusAttribute> attributes) {
        if (authenticator.length != RadiusProtocol.AUTHENTICATOR_LENGTH) {
            throw new IllegalArgumentException(
                    "RADIUS authenticator must be 16 bytes; got " + authenticator.length);
        }
        int length = RadiusProtocol.HEADER_LENGTH;
        for (RadiusAttribute attribute : attributes) {
            length += attribute.value().length + 2;
        }
        if (length > RadiusProtocol.MAX_PACKET_LENGTH) {
            throw new IllegalArgumentException(
                    "RADIUS packet exceeds " + RadiusProtocol.MAX_PACKET_LENGTH + " bytes");
        }
        byte[] packet = new byte[length];
        packet[0] = (byte) code;
        packet[1] = (byte) identifier;
        writeUnsignedShort(packet, 2, length);
        System.arraycopy(authenticator, 0, packet, 4, RadiusProtocol.AUTHENTICATOR_LENGTH);
        int offset = RadiusProtocol.HEADER_LENGTH;
        for (RadiusAttribute attribute : attributes) {
            byte[] value = attribute.value();
            if (value.length > 253) {
                throw new IllegalArgumentException(
                        "RADIUS attribute " + attribute.type() + " is too long");
            }
            packet[offset] = (byte) attribute.type();
            packet[offset + 1] = (byte) (value.length + 2);
            System.arraycopy(value, 0, packet, offset + 2, value.length);
            offset += value.length + 2;
        }
        return packet;
    }

    public byte[] zeroMessageAuthenticator(byte[] datagram) {
        byte[] copy = datagram.clone();
        int offset = RadiusProtocol.HEADER_LENGTH;
        while (offset + 1 < copy.length) {
            int type = copy[offset] & 0xFF;
            int attributeLength = copy[offset + 1] & 0xFF;
            if (attributeLength < 2) {
                return copy;
            }
            if (type == RadiusProtocol.ATTRIBUTE_MESSAGE_AUTHENTICATOR) {
                Arrays.fill(copy, offset + 2, offset + attributeLength, (byte) 0);
            }
            offset += attributeLength;
        }
        return copy;
    }

    private static int readUnsignedShort(byte[] source, int offset) {
        return ((source[offset] & 0xFF) << 8) | (source[offset + 1] & 0xFF);
    }

    private static void writeUnsignedShort(byte[] target, int offset, int value) {
        target[offset] = (byte) (value >>> 8);
        target[offset + 1] = (byte) value;
    }
}