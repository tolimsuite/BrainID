package cn.tolim.brainid.sso.radius;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RadiusPapTest {

    private static final byte[] SECRET = "0123456789abcdef".getBytes(StandardCharsets.UTF_8);
    private static final byte[] REQUEST_AUTHENTICATOR = authenticator();

    private final DeterministicDigest digest = new DeterministicDigest();
    private final RadiusPapCipher cipher = new RadiusPapCipher(digest);

    @Test
    void hidesASingleBlockPasswordBehindTheRequestAuthenticator() {
        byte[] password = "s3cret".getBytes(StandardCharsets.UTF_8);

        byte[] encrypted = cipher.encrypt(SECRET, REQUEST_AUTHENTICATOR, password);

        assertThat(encrypted).hasSize(16);
        byte[] mask = digest.md5(concat(SECRET, REQUEST_AUTHENTICATOR));
        for (int index = 0; index < 16; index++) {
            byte expected = index < password.length
                    ? (byte) (password[index] ^ mask[index]) : mask[index];
            assertThat(encrypted[index]).isEqualTo(expected);
        }
    }

    @Test
    void chainsAdditionalBlocksWithThePreviousPlaintextBlock() {
        byte[] password = "0123456789abcdefghij".getBytes(StandardCharsets.UTF_8);

        byte[] encrypted = cipher.encrypt(SECRET, REQUEST_AUTHENTICATOR, password);

        assertThat(encrypted).hasSize(32);
        byte[] firstPlaintext = Arrays.copyOfRange(password, 0, 16);
        byte[] mask = digest.md5(concat(SECRET, firstPlaintext));
        for (int index = 0; index < 4; index++) {
            assertThat(encrypted[16 + index])
                    .isEqualTo((byte) (password[16 + index] ^ mask[index]));
        }
    }

    @Test
    void decryptsPaddedPasswordsBackToTheirOriginalLength() {
        byte[] password = "0123456789abcdefghij".getBytes(StandardCharsets.UTF_8);

        byte[] encrypted = cipher.encrypt(SECRET, REQUEST_AUTHENTICATOR, password);

        assertThat(cipher.decrypt(SECRET, REQUEST_AUTHENTICATOR, encrypted))
                .isEqualTo(password);
    }

    @Test
    void decryptsAnEmptyPasswordToNoBytes() {
        byte[] encrypted = cipher.encrypt(SECRET, REQUEST_AUTHENTICATOR, new byte[0]);

        assertThat(encrypted).hasSize(16);
        assertThat(cipher.decrypt(SECRET, REQUEST_AUTHENTICATOR, encrypted)).isEmpty();
    }

    @Test
    void rejectsPasswordsThatAreNotWholeBlocks() {
        assertThatThrownBy(() -> cipher.decrypt(SECRET, REQUEST_AUTHENTICATOR, new byte[17]))
                .isInstanceOf(RadiusPacketFormatException.class)
                .hasMessageContaining("16-byte blocks");
        assertThatThrownBy(() -> cipher.decrypt(SECRET, REQUEST_AUTHENTICATOR, new byte[0]))
                .isInstanceOf(RadiusPacketFormatException.class);
        assertThatThrownBy(() -> cipher.decrypt(SECRET, REQUEST_AUTHENTICATOR, new byte[144]))
                .isInstanceOf(RadiusPacketFormatException.class);
    }

    private static byte[] authenticator() {
        byte[] authenticator = new byte[16];
        for (int index = 0; index < authenticator.length; index++) {
            authenticator[index] = (byte) (0x40 + index);
        }
        return authenticator;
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