package cn.tolim.brainid.sso.radius;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MessageAuthenticatorTest {

    private static final byte[] SECRET = "0123456789abcdef".getBytes(StandardCharsets.UTF_8);

    private final DeterministicDigest digest = new DeterministicDigest();
    private final RadiusMessageAuthenticator messageAuthenticator =
            new RadiusMessageAuthenticator(digest);
    private final RadiusPacketCodec codec = new RadiusPacketCodec();

    @Test
    void acceptsAPacketWhoseMessageAuthenticatorMatches() {
        byte[] datagram = requestWithZeroedMessageAuthenticator();
        byte[] expected = digest.hmacMd5(SECRET, datagram);
        byte[] signed = requestWithMessageAuthenticator(expected);

        assertThat(messageAuthenticator.verify(SECRET, signed, expected)).isTrue();
    }

    @Test
    void rejectsAPacketWhoseMessageAuthenticatorDiffers() {
        byte[] datagram = requestWithZeroedMessageAuthenticator();
        byte[] expected = digest.hmacMd5(SECRET, datagram);
        byte[] tampered = expected.clone();
        tampered[0] ^= 0x01;

        assertThat(messageAuthenticator.verify(SECRET, datagram, tampered)).isFalse();
    }

    @Test
    void coversEveryOtherAttributeOfThePacket() {
        byte[] datagram = requestWithZeroedMessageAuthenticator();
        byte[] expected = digest.hmacMd5(SECRET, datagram);
        byte[] tampered = datagram.clone();
        int attributeOffset = RadiusProtocol.HEADER_LENGTH;
        tampered[attributeOffset + 2] ^= 0x01;

        assertThat(messageAuthenticator.verify(SECRET, tampered, expected)).isFalse();
    }

    @Test
    void computesTheDigestOverTheZeroedAttribute() {
        byte[] expected = digest.hmacMd5(SECRET, requestWithZeroedMessageAuthenticator());

        assertThat(messageAuthenticator.compute(
                SECRET, requestWithMessageAuthenticator(expected)))
                .isEqualTo(expected);
    }

    private byte[] requestWithZeroedMessageAuthenticator() {
        return requestWithMessageAuthenticator(new byte[16]);
    }

    private byte[] requestWithMessageAuthenticator(byte[] value) {
        return codec.encode(new RadiusPacket(RadiusProtocol.ACCESS_REQUEST, 9,
                new byte[16], List.of(
                        new RadiusAttribute(RadiusProtocol.ATTRIBUTE_USER_NAME,
                                "alice".getBytes(StandardCharsets.UTF_8)),
                        new RadiusAttribute(
                                RadiusProtocol.ATTRIBUTE_MESSAGE_AUTHENTICATOR, value))));
    }

    private static byte[] concat(byte[] first, byte[] second) {
        byte[] result = Arrays.copyOf(first, first.length + second.length);
        System.arraycopy(second, 0, result, first.length, second.length);
        return result;
    }

    private static final class DeterministicDigest implements RadiusDigest {

        @Override
        public byte[] md5(byte[] data) {
            int hash = 17;
            for (byte value : data) {
                hash = hash * 31 + value;
            }
            byte[] result = new byte[16];
            for (int index = 0; index < result.length; index++) {
                result[index] = (byte) (hash >>> (8 * (index % 4)));
            }
            return result;
        }

        @Override
        public byte[] hmacMd5(byte[] key, byte[] data) {
            return md5(concat(key, data));
        }
    }
}