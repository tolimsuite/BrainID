package cn.tolim.brainid.sso.radius;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RadiusPacketCodecTest {

    private final RadiusPacketCodec codec = new RadiusPacketCodec();

    @Test
    void roundTripsAPacketWithAttributes() {
        byte[] authenticator = authenticator();
        RadiusPacket original = new RadiusPacket(
                RadiusProtocol.ACCESS_REQUEST, 7, authenticator,
                List.of(
                        new RadiusAttribute(RadiusProtocol.ATTRIBUTE_USER_NAME,
                                "alice".getBytes(StandardCharsets.UTF_8)),
                        new RadiusAttribute(RadiusProtocol.ATTRIBUTE_NAS_IP_ADDRESS,
                                new byte[]{10, 0, 0, 1})));

        RadiusPacket parsed = codec.parse(codec.encode(original));

        assertThat(parsed.code()).isEqualTo(RadiusProtocol.ACCESS_REQUEST);
        assertThat(parsed.identifier()).isEqualTo(7);
        assertThat(parsed.authenticator()).containsExactly(authenticator);
        assertThat(parsed.attributes()).hasSize(2);
        assertThat(parsed.attributes(RadiusProtocol.ATTRIBUTE_USER_NAME)).singleElement()
                .satisfies(attribute -> assertThat(attribute.value())
                        .isEqualTo("alice".getBytes(StandardCharsets.UTF_8)));
        assertThat(parsed.attributes(RadiusProtocol.ATTRIBUTE_NAS_IP_ADDRESS)).singleElement()
                .satisfies(attribute -> assertThat(attribute.value())
                        .containsExactly(10, 0, 0, 1));
    }

    @Test
    void rejectsPacketsWhoseDeclaredLengthDiffers() {
        byte[] datagram = codec.encode(new RadiusPacket(RadiusProtocol.ACCESS_REQUEST, 1,
                new byte[16], List.of()));
        datagram[3] = (byte) (datagram[3] - 1);

        assertThatThrownBy(() -> codec.parse(datagram))
                .isInstanceOf(RadiusPacketFormatException.class)
                .hasMessageContaining("declares");
    }

    @Test
    void rejectsTruncatedHeaders() {
        assertThatThrownBy(() -> codec.parse(new byte[19]))
                .isInstanceOf(RadiusPacketFormatException.class)
                .hasMessageContaining("header");
    }

    @Test
    void rejectsAttributesWithAnInvalidLength() {
        byte[] datagram = new byte[22];
        datagram[0] = RadiusProtocol.ACCESS_REQUEST;
        datagram[3] = 22;
        datagram[20] = 1;
        datagram[21] = 1;

        assertThatThrownBy(() -> codec.parse(datagram))
                .isInstanceOf(RadiusPacketFormatException.class)
                .hasMessageContaining("invalid length");
    }

    @Test
    void rejectsPacketsLargerThanTheProtocolLimit() {
        byte[] datagram = new byte[RadiusProtocol.MAX_PACKET_LENGTH + 1];
        datagram[0] = RadiusProtocol.ACCESS_REQUEST;
        datagram[3] = (byte) (datagram.length & 0xFF);
        datagram[2] = (byte) (datagram.length >>> 8);

        assertThatThrownBy(() -> codec.parse(datagram))
                .isInstanceOf(RadiusPacketFormatException.class)
                .hasMessageContaining("exceeds");
    }

    @Test
    void zeroesTheMessageAuthenticatorValueWithoutMutatingTheOriginal() {
        byte[] messageAuthenticator = new byte[16];
        for (int index = 0; index < messageAuthenticator.length; index++) {
            messageAuthenticator[index] = (byte) (index + 1);
        }
        byte[] datagram = codec.encode(new RadiusPacket(RadiusProtocol.ACCESS_REQUEST, 2,
                new byte[16], List.of(new RadiusAttribute(
                        RadiusProtocol.ATTRIBUTE_MESSAGE_AUTHENTICATOR,
                        messageAuthenticator))));

        byte[] zeroed = codec.zeroMessageAuthenticator(datagram);

        assertThat(codec.parse(zeroed)
                .attributes(RadiusProtocol.ATTRIBUTE_MESSAGE_AUTHENTICATOR))
                .singleElement()
                .satisfies(attribute -> assertThat(attribute.value())
                        .containsExactly(new byte[16]));
        assertThat(codec.parse(datagram)
                .attributes(RadiusProtocol.ATTRIBUTE_MESSAGE_AUTHENTICATOR))
                .singleElement()
                .satisfies(attribute -> assertThat(attribute.value())
                        .containsExactly(messageAuthenticator));
    }

    private static byte[] authenticator() {
        byte[] authenticator = new byte[16];
        for (int index = 0; index < authenticator.length; index++) {
            authenticator[index] = (byte) (index * 3);
        }
        return authenticator;
    }
}