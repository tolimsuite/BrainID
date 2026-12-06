package cn.tolim.brainid.sso.radius;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class RadiusChapTest {

    private final DeterministicRadiusDigest digest = new DeterministicRadiusDigest();

    @Test
    void acceptsTheResponseDerivedFromTheIdentifierPasswordAndChallenge() {
        byte identifier = 0x42;
        byte[] challenge = challenge();
        byte[] password = "s3cret".getBytes(StandardCharsets.UTF_8);
        byte[] expected = digest.md5(concat(new byte[]{identifier}, password, challenge));
        byte[] chapPassword = concat(new byte[]{identifier}, expected);

        assertThat(RadiusChap.matches(digest, chapPassword, challenge, "s3cret")).isTrue();
    }

    @Test
    void rejectsAResponseWhoseLengthIsNotSeventeen() {
        AtomicInteger digestCalls = new AtomicInteger();
        RadiusDigest countingDigest = new CountingRadiusDigest(digest, digestCalls);

        assertThat(RadiusChap.matches(countingDigest, new byte[16], challenge(), "s3cret"))
                .isFalse();
        assertThat(RadiusChap.matches(countingDigest, new byte[18], challenge(), "s3cret"))
                .isFalse();
        assertThat(digestCalls).hasValue(0);
    }

    @Test
    void rejectsTheCorrectResponseForAnotherPassword() {
        byte identifier = 0x42;
        byte[] challenge = challenge();
        byte[] response = digest.md5(concat(new byte[]{identifier},
                "s3cret".getBytes(StandardCharsets.UTF_8), challenge));
        byte[] chapPassword = concat(new byte[]{identifier}, response);

        assertThat(RadiusChap.matches(digest, chapPassword, challenge, "wrong-password"))
                .isFalse();
    }

    @Test
    void rejectsAResponseComputedWithAnotherChallenge() {
        byte identifier = 0x42;
        byte[] password = "s3cret".getBytes(StandardCharsets.UTF_8);
        byte[] response = digest.md5(concat(new byte[]{identifier}, password, challenge()));
        byte[] chapPassword = concat(new byte[]{identifier}, response);

        assertThat(RadiusChap.matches(digest, chapPassword, new byte[]{1, 2, 3, 4}, "s3cret"))
                .isFalse();
    }

    @Test
    void rejectsAResponseCarryingAnotherIdentifier() {
        byte[] challenge = challenge();
        byte[] response = digest.md5(concat(new byte[]{0x42},
                "s3cret".getBytes(StandardCharsets.UTF_8), challenge));
        byte[] chapPassword = concat(new byte[]{0x43}, response);

        assertThat(RadiusChap.matches(digest, chapPassword, challenge, "s3cret")).isFalse();
    }

    private static byte[] challenge() {
        byte[] challenge = new byte[16];
        for (int index = 0; index < challenge.length; index++) {
            challenge[index] = (byte) (0x20 + index);
        }
        return challenge;
    }

    private static byte[] concat(byte[]... parts) {
        int length = 0;
        for (byte[] part : parts) {
            length += part.length;
        }
        byte[] result = new byte[length];
        int offset = 0;
        for (byte[] part : parts) {
            System.arraycopy(part, 0, result, offset, part.length);
            offset += part.length;
        }
        return result;
    }

    private static final class CountingRadiusDigest implements RadiusDigest {

        private final RadiusDigest delegate;

        private final AtomicInteger calls;

        private CountingRadiusDigest(RadiusDigest delegate, AtomicInteger calls) {
            this.delegate = delegate;
            this.calls = calls;
        }

        @Override
        public byte[] md5(byte[] data) {
            calls.incrementAndGet();
            return delegate.md5(data);
        }

        @Override
        public byte[] hmacMd5(byte[] key, byte[] data) {
            calls.incrementAndGet();
            return delegate.hmacMd5(key, data);
        }
    }

    private static final class DeterministicRadiusDigest implements RadiusDigest {

        @Override
        public byte[] md5(byte[] data) {
            int hash = 17;
            for (byte value : data) {
                hash = hash * 31 + value;
            }
            byte[] digest = new byte[16];
            for (int index = 0; index < digest.length; index++) {
                digest[index] = (byte) (hash >>> (8 * (index % 4)));
            }
            return digest;
        }

        @Override
        public byte[] hmacMd5(byte[] key, byte[] data) {
            return md5(concat(key, data));
        }
    }
}