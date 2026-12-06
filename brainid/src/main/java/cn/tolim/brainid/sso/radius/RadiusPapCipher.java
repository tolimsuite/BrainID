package cn.tolim.brainid.sso.radius;

import java.util.Arrays;

public final class RadiusPapCipher {

    private static final int BLOCK_LENGTH = 16;
    private static final int MAX_PASSWORD_LENGTH = 128;

    private final RadiusDigest digest;

    public RadiusPapCipher(RadiusDigest digest) {
        this.digest = digest;
    }

    public byte[] encrypt(byte[] sharedSecret, byte[] requestAuthenticator, byte[] clearPassword) {
        if (clearPassword.length > MAX_PASSWORD_LENGTH) {
            throw new IllegalArgumentException(
                    "RADIUS passwords are limited to " + MAX_PASSWORD_LENGTH + " bytes");
        }
        int blockCount = Math.max(1,
                (clearPassword.length + BLOCK_LENGTH - 1) / BLOCK_LENGTH);
        byte[] plaintext = new byte[blockCount * BLOCK_LENGTH];
        System.arraycopy(clearPassword, 0, plaintext, 0, clearPassword.length);
        byte[] encrypted = new byte[plaintext.length];
        byte[] previous = requestAuthenticator.clone();
        for (int block = 0; block < blockCount; block++) {
            int offset = block * BLOCK_LENGTH;
            byte[] hash = digest.md5(RadiusBytes.concat(sharedSecret, previous));
            for (int index = 0; index < BLOCK_LENGTH; index++) {
                encrypted[offset + index] = (byte) (plaintext[offset + index] ^ hash[index]);
            }
            previous = Arrays.copyOfRange(plaintext, offset, offset + BLOCK_LENGTH);
        }
        return encrypted;
    }

    public byte[] decrypt(byte[] sharedSecret, byte[] requestAuthenticator,
                          byte[] encryptedPassword) {
        if (encryptedPassword.length == 0
                || encryptedPassword.length % BLOCK_LENGTH != 0
                || encryptedPassword.length > MAX_PASSWORD_LENGTH) {
            throw new RadiusPacketFormatException(
                    "RADIUS User-Password must be 16 to 128 bytes in 16-byte blocks");
        }
        byte[] clear = new byte[encryptedPassword.length];
        byte[] previous = requestAuthenticator.clone();
        for (int block = 0; block < encryptedPassword.length / BLOCK_LENGTH; block++) {
            int offset = block * BLOCK_LENGTH;
            byte[] hash = digest.md5(RadiusBytes.concat(sharedSecret, previous));
            for (int index = 0; index < BLOCK_LENGTH; index++) {
                clear[offset + index] =
                        (byte) (encryptedPassword[offset + index] ^ hash[index]);
            }
            previous = Arrays.copyOfRange(clear, offset, offset + BLOCK_LENGTH);
        }
        int end = clear.length;
        while (end > 0 && clear[end - 1] == 0) {
            end--;
        }
        return Arrays.copyOf(clear, end);
    }
}